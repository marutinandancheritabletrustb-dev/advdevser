package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.AlertDialog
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.core.DocumentAttachmentHelper
import com.example.data.AdvocateReview
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.GoldContainer
import com.example.ui.theme.NavyDark
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.VerifiedGreen
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.appColors
import java.util.Locale

@Composable
fun UserAvatar(
    name: String,
    photoUrl: String?,
    modifier: Modifier = Modifier,
    sizeDp: Int = 46,
    showGoldRing: Boolean = false,
    isVerified: Boolean = false,
    availabilityStatus: String? = null
) {
    val cleanInitials = remember(name) {
        val stripped = name.removePrefix("Adv.").removePrefix("Adv").trim()
        val parts = stripped.split(" ").filter { it.isNotBlank() }
        when {
            parts.size >= 2 -> "${parts[0].first()}${parts[1].first()}".uppercase()
            stripped.length >= 2 -> stripped.take(2).uppercase()
            stripped.isNotEmpty() -> stripped.uppercase()
            else -> "HA"
        }
    }

    val decodedLocalBitmap = remember(photoUrl) {
        if (!photoUrl.isNullOrBlank() && photoUrl.startsWith("data:")) {
            DocumentAttachmentHelper.decodeBase64ToBitmap(photoUrl)
        } else {
            null
        }
    }

    val ringBorder = if (showGoldRing) {
        Modifier.border(2.dp, GoldAccent, CircleShape).padding(2.dp)
    } else {
        Modifier
    }

    Box(
        modifier = modifier.size(sizeDp.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(ringBorder)
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(listOf(NavyPrimary, NavyDark))
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = cleanInitials,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = (sizeDp * 0.34f).coerceIn(11f, 28f).sp
                ),
                color = GoldAccent,
                fontWeight = FontWeight.Bold
            )

            if (decodedLocalBitmap != null) {
                Image(
                    bitmap = decodedLocalBitmap.asImageBitmap(),
                    contentDescription = "$name profile picture",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else if (!photoUrl.isNullOrBlank() && (photoUrl.startsWith("http://") || photoUrl.startsWith("https://"))) {
                AsyncImage(
                    model = photoUrl,
                    contentDescription = "$name profile picture",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        if (availabilityStatus != null) {
            val dotColor = when (availabilityStatus.uppercase()) {
                "AVAILABLE" -> VerifiedGreen
                "BUSY", "IN_COURT" -> WarningAmber
                else -> Color(0xFF9E9E9E)
            }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size((sizeDp * 0.28f).coerceIn(10f, 18f).dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(2.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
        } else if (isVerified) {
            Icon(
                imageVector = Icons.Filled.Verified,
                contentDescription = "Verified Credentials",
                tint = VerifiedGreen,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size((sizeDp * 0.32f).coerceIn(14f, 22f).dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surface)
            )
        }
    }
}

@Composable
fun AdvocateRatingSummaryPill(
    reviews: List<AdvocateReview>,
    modifier: Modifier = Modifier
) {
    if (reviews.isEmpty()) return
    val semantic = MaterialTheme.appColors
    val avg = remember(reviews) {
        reviews.map { it.rating.toDouble() }.average()
    }
    Surface(
        modifier = modifier,
        color = semantic.goldBg,
        shape = AppDesignTokens.PillShape,
        border = BorderStroke(0.8.dp, semantic.gold.copy(alpha = 0.55f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Filled.Star,
                contentDescription = "Average Rating",
                tint = semantic.gold,
                modifier = Modifier.size(13.dp)
            )
            Spacer(modifier = Modifier.width(3.dp))
            Text(
                text = String.format(Locale.US, "%.1f", avg),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = semantic.onGoldBg
            )
            Text(
                text = " (${reviews.size})",
                style = MaterialTheme.typography.labelSmall,
                color = semantic.onGoldBg.copy(alpha = 0.78f)
            )
        }
    }
}

@Composable
fun DocumentPreviewDialog(
    fileName: String,
    fileType: String,
    mimeType: String?,
    base64Data: String?,
    sizeBytes: Long?,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var pdfPages by remember(base64Data) { mutableStateOf<List<Bitmap>?>(null) }
    var pdfLoading by remember(base64Data) { mutableStateOf(fileType == "PDF" && !base64Data.isNullOrBlank()) }
    var pdfError by remember(base64Data) { mutableStateOf<String?>(null) }
    var externalError by remember { mutableStateOf<String?>(null) }
    var zoomed by remember { mutableStateOf(false) }

    val imageBitmap = remember(base64Data, fileType) {
        if (fileType == "IMAGE" && !base64Data.isNullOrBlank()) {
            DocumentAttachmentHelper.decodeBase64ToBitmap(base64Data)
        } else null
    }

    val isPlainText = remember(mimeType, fileName) {
        mimeType?.startsWith("text/") == true || fileName.endsWith(".txt", ignoreCase = true)
    }

    val textPreview = remember(base64Data, isPlainText) {
        if (isPlainText && !base64Data.isNullOrBlank()) {
            DocumentAttachmentHelper.decodeTextPreview(base64Data)
        } else null
    }

    LaunchedEffect(base64Data, fileType) {
        if (fileType == "PDF" && !base64Data.isNullOrBlank()) {
            pdfLoading = true
            pdfError = null
            DocumentAttachmentHelper.renderPdfPages(context, base64Data, fileName)
                .onSuccess { pages ->
                    pdfPages = pages
                    pdfLoading = false
                }
                .onFailure { err ->
                    pdfError = err.localizedMessage ?: "Unable to render PDF preview in-app."
                    pdfLoading = false
                }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Surface(
                    color = NavyPrimary,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = when (fileType) {
                                "PDF" -> Icons.Filled.PictureAsPdf
                                "IMAGE" -> Icons.Filled.Image
                                else -> Icons.Filled.Description
                            },
                            contentDescription = fileType,
                            tint = GoldAccent,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = fileName.ifBlank { "Document Attachment" },
                                style = MaterialTheme.typography.titleSmall,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val sizeLabel = DocumentAttachmentHelper.formatFileSize(sizeBytes)
                            Text(
                                text = listOfNotNull(
                                    fileType,
                                    sizeLabel.takeIf { it.isNotBlank() },
                                    mimeType?.substringAfter('/')?.uppercase()
                                ).joinToString(" • "),
                                style = MaterialTheme.typography.labelSmall,
                                color = GoldAccent
                            )
                        }
                        if (fileType == "IMAGE" && imageBitmap != null) {
                            IconButton(onClick = { zoomed = !zoomed }) {
                                Icon(
                                    imageVector = if (zoomed) Icons.Filled.ZoomOut else Icons.Filled.ZoomIn,
                                    contentDescription = if (zoomed) "Reset zoom" else "Zoom in",
                                    tint = Color.White
                                )
                            }
                        }
                        if (!base64Data.isNullOrBlank()) {
                            IconButton(
                                onClick = {
                                    externalError = null
                                    DocumentAttachmentHelper.openAttachmentExternally(
                                        context = context,
                                        base64Data = base64Data,
                                        fileName = fileName,
                                        mimeType = mimeType
                                    ).onFailure {
                                        externalError = "No external viewer installed for this file type."
                                    }
                                },
                                modifier = Modifier.testTag("doc_preview_open_external")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                    contentDescription = "Open in external app",
                                    tint = Color.White
                                )
                            }
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("doc_preview_close")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Close viewer",
                                tint = Color.White
                            )
                        }
                    }
                }

                if (externalError != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = externalError!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                        )
                    }
                }

                // Body
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.background),
                    contentAlignment = Alignment.Center
                ) {
                    when {
                        base64Data.isNullOrBlank() -> {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Description,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(48.dp)
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = "Attachment Reference Only",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "This earlier message recorded the file name ($fileName) before direct file sync was enabled. Please re-attach the file to preview and open it across devices.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }

                        fileType == "IMAGE" && imageBitmap != null -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clickable { zoomed = !zoomed }
                                    .padding(10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Image(
                                    bitmap = imageBitmap.asImageBitmap(),
                                    contentDescription = fileName,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .graphicsLayer(
                                            scaleX = if (zoomed) 1.85f else 1f,
                                            scaleY = if (zoomed) 1.85f else 1f
                                        )
                                )
                            }
                        }

                        fileType == "PDF" -> {
                            when {
                                pdfLoading -> {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        CircularProgressIndicator()
                                        Spacer(modifier = Modifier.height(10.dp))
                                        Text(
                                            text = "Rendering PDF pages...",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                !pdfPages.isNullOrEmpty() -> {
                                    LazyColumn(
                                        modifier = Modifier.fillMaxSize(),
                                        contentPadding = PaddingValues(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        itemsIndexed(pdfPages!!) { index, pageBitmap ->
                                            Card(
                                                modifier = Modifier.fillMaxWidth(),
                                                colors = CardDefaults.cardColors(containerColor = Color.White),
                                                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                                            ) {
                                                Column {
                                                    Image(
                                                        bitmap = pageBitmap.asImageBitmap(),
                                                        contentDescription = "PDF Page ${index + 1}",
                                                        contentScale = ContentScale.FillWidth,
                                                        modifier = Modifier.fillMaxWidth()
                                                    )
                                                    Text(
                                                        text = "Page ${index + 1} of ${pdfPages!!.size}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = Color(0xFF425466),
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .background(Color(0xFFF3F5F8))
                                                            .padding(horizontal = 12.dp, vertical = 4.dp),
                                                        textAlign = TextAlign.End
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                                else -> {
                                    Column(
                                        modifier = Modifier.padding(24.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.PictureAsPdf,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(52.dp)
                                        )
                                        Spacer(modifier = Modifier.height(10.dp))
                                        Text(
                                            text = pdfError ?: "PDF Ready to Open",
                                            style = MaterialTheme.typography.titleSmall,
                                            textAlign = TextAlign.Center
                                        )
                                        Spacer(modifier = Modifier.height(12.dp))
                                        Button(
                                            onClick = {
                                                DocumentAttachmentHelper.openAttachmentExternally(
                                                    context, base64Data, fileName, mimeType ?: "application/pdf"
                                                ).onFailure {
                                                    externalError = "No PDF reader app found on this device."
                                                }
                                            }
                                        ) {
                                            Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text("Open in PDF Viewer")
                                        }
                                    }
                                }
                            }
                        }

                        textPreview != null -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState())
                                    .padding(16.dp)
                            ) {
                                Text(
                                    text = textPreview,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                            }
                        }

                        else -> {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Description,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(56.dp)
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = fileName,
                                    style = MaterialTheme.typography.titleMedium,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Tap below to view this file in your preferred Android document viewer.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(16.dp))
                                Button(
                                    onClick = {
                                        DocumentAttachmentHelper.openAttachmentExternally(
                                            context, base64Data, fileName, mimeType
                                        ).onFailure {
                                            externalError = "No app installed to open this file format."
                                        }
                                    }
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Open with Device App")
                                }
                            }
                        }
                    }
                }

                // Footer action strip
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!base64Data.isNullOrBlank()) {
                        OutlinedButton(
                            onClick = {
                                externalError = null
                                DocumentAttachmentHelper.openAttachmentExternally(
                                    context, base64Data, fileName, mimeType
                                ).onFailure {
                                    externalError = "No external viewer installed for this file type."
                                }
                            }
                        ) {
                            Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Open Externally")
                        }
                    } else {
                        Spacer(modifier = Modifier.width(4.dp))
                    }
                    Button(onClick = onDismiss) {
                        Text("Done")
                    }
                }
            }
        }
    }
}

@Composable
fun RateAdvocateDialog(
    advocateName: String,
    advocatePhotoUrl: String?,
    matterSubject: String,
    existingReview: AdvocateReview? = null,
    onSubmit: (rating: Int, comment: String?) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedRating by remember(existingReview) {
        mutableIntStateOf((existingReview?.rating?.toInt() ?: 5).coerceIn(1, 5))
    }
    var comment by remember(existingReview) {
        mutableStateOf(existingReview?.comment ?: "")
    }

    val ratingLabel = when (selectedRating) {
        1 -> "Needs Improvement"
        2 -> "Fair"
        3 -> "Good"
        4 -> "Very Good"
        else -> "Excellent Counsel"
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                UserAvatar(
                    name = advocateName,
                    photoUrl = advocatePhotoUrl,
                    sizeDp = 42,
                    showGoldRing = true
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = if (existingReview != null) "Update Your Rating" else "Rate Completed Work",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = advocateName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Matter: $matterSubject",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    (1..5).forEach { star ->
                        IconButton(
                            onClick = { selectedRating = star },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("rate_star_$star")
                        ) {
                            Icon(
                                imageVector = if (star <= selectedRating) Icons.Filled.Star else Icons.Outlined.StarOutline,
                                contentDescription = "$star star rating",
                                tint = if (star <= selectedRating) GoldAccent else MaterialTheme.colorScheme.outline,
                                modifier = Modifier.size(34.dp)
                            )
                        }
                    }
                }

                Text(
                    text = "$selectedRating / 5 — $ratingLabel",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )

                OutlinedTextField(
                    value = comment,
                    onValueChange = { if (it.length <= 1000) comment = it },
                    label = { Text("Comment (Optional)") },
                    placeholder = { Text("Share feedback on communication, timeliness, and legal clarity...") },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("rate_comment_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSubmit(selectedRating, comment.trim().takeIf { it.isNotBlank() })
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                modifier = Modifier.testTag("submit_rating_button")
            ) {
                Text(if (existingReview != null) "Update Rating" else "Submit Rating")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
