package com.example.core

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color as AndroidColor
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import android.util.Base64
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.min

data class EncodedAttachment(
    val fileName: String,
    val mimeType: String,
    val attachmentType: String, // "IMAGE", "PDF", "DOC"
    val sizeBytes: Long,
    val base64Data: String
)

object DocumentAttachmentHelper {
    // Keep base64 payload comfortably inside Firestore's 1 MiB document limit (~640 KB base64 max)
    const val MAX_RAW_DOCUMENT_BYTES = 480 * 1024
    const val MAX_BASE64_CHARS = 680_000
    const val MAX_PROFILE_PHOTO_BASE64_CHARS = 120_000

    fun resolveFileName(context: Context, uri: Uri): String {
        return try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }?.takeIf { it.isNotBlank() } ?: uri.lastPathSegment?.substringAfterLast('/') ?: "document_file"
        } catch (_: Exception) {
            uri.lastPathSegment?.substringAfterLast('/') ?: "document_file"
        }.take(180)
    }

    fun resolveMimeType(context: Context, uri: Uri, fileName: String): String {
        val fromResolver = try {
            context.contentResolver.getType(uri)
        } catch (_: Exception) {
            null
        }
        if (!fromResolver.isNullOrBlank()) return fromResolver
        val lower = fileName.lowercase()
        return when {
            lower.endsWith(".pdf") -> "application/pdf"
            lower.endsWith(".jpg") || lower.endsWith(".jpeg") -> "image/jpeg"
            lower.endsWith(".png") -> "image/png"
            lower.endsWith(".webp") -> "image/webp"
            lower.endsWith(".txt") -> "text/plain"
            lower.endsWith(".doc") -> "application/msword"
            lower.endsWith(".docx") -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
            lower.endsWith(".xls") || lower.endsWith(".xlsx") -> "application/vnd.ms-excel"
            else -> "application/octet-stream"
        }
    }

    fun classifyAttachmentType(mimeType: String, fileName: String): String {
        val lowerMime = mimeType.lowercase()
        val lowerName = fileName.lowercase()
        return when {
            lowerMime.startsWith("image/") || lowerName.endsWith(".jpg") || lowerName.endsWith(".jpeg") || lowerName.endsWith(".png") || lowerName.endsWith(".webp") -> "IMAGE"
            lowerMime == "application/pdf" || lowerName.endsWith(".pdf") -> "PDF"
            else -> "DOC"
        }
    }

    suspend fun encodePickedFile(context: Context, uri: Uri): Result<EncodedAttachment> = withContext(Dispatchers.IO) {
        try {
            val fileName = resolveFileName(context, uri)
            val mimeType = resolveMimeType(context, uri, fileName)
            val type = classifyAttachmentType(mimeType, fileName)

            if (type == "IMAGE") {
                val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: return@withContext Result.failure(IllegalStateException("Could not read selected image."))
                val compressed = compressImageBytes(rawBytes, maxDimension = 1080, targetMaxBytes = 320 * 1024)
                    ?: return@withContext Result.failure(IllegalStateException("Unsupported or corrupted image file."))
                val b64 = Base64.encodeToString(compressed, Base64.NO_WRAP)
                if (b64.length > MAX_BASE64_CHARS) {
                    return@withContext Result.failure(IllegalStateException("Image is too large even after compression. Choose a smaller image."))
                }
                return@withContext Result.success(
                    EncodedAttachment(
                        fileName = if (fileName.contains('.')) fileName else "$fileName.jpg",
                        mimeType = "image/jpeg",
                        attachmentType = "IMAGE",
                        sizeBytes = compressed.size.toLong(),
                        base64Data = b64
                    )
                )
            } else {
                val rawBytes = context.contentResolver.openInputStream(uri)?.use { input ->
                    val out = ByteArrayOutputStream()
                    val buf = ByteArray(8192)
                    var total = 0
                    while (true) {
                        val read = input.read(buf)
                        if (read <= 0) break
                        total += read
                        if (total > MAX_RAW_DOCUMENT_BYTES) {
                            return@withContext Result.failure(
                                IllegalStateException("File exceeds 480 KB direct sync limit. Please select a smaller PDF or document (or compress it first).")
                            )
                        }
                        out.write(buf, 0, read)
                    }
                    out.toByteArray()
                } ?: return@withContext Result.failure(IllegalStateException("Unable to read selected document."))

                if (rawBytes.isEmpty()) {
                    return@withContext Result.failure(IllegalStateException("Selected document is empty."))
                }
                val b64 = Base64.encodeToString(rawBytes, Base64.NO_WRAP)
                return@withContext Result.success(
                    EncodedAttachment(
                        fileName = fileName,
                        mimeType = mimeType,
                        attachmentType = type,
                        sizeBytes = rawBytes.size.toLong(),
                        base64Data = b64
                    )
                )
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun encodeProfilePhotoDataUri(context: Context, uri: Uri): Result<String> = withContext(Dispatchers.IO) {
        try {
            val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return@withContext Result.failure(IllegalStateException("Unable to read selected photo."))
            val compressed = compressImageBytes(rawBytes, maxDimension = 280, targetMaxBytes = 48 * 1024)
                ?: return@withContext Result.failure(IllegalStateException("Could not decode selected photo."))
            val b64 = Base64.encodeToString(compressed, Base64.NO_WRAP)
            val dataUri = "data:image/jpeg;base64,$b64"
            if (dataUri.length > MAX_PROFILE_PHOTO_BASE64_CHARS) {
                return@withContext Result.failure(IllegalStateException("Profile photo is too large. Choose another photo."))
            }
            Result.success(dataUri)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun compressImageBytes(rawBytes: ByteArray, maxDimension: Int, targetMaxBytes: Int): ByteArray? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sample = 1
        while ((bounds.outWidth / sample) > maxDimension * 2 || (bounds.outHeight / sample) > maxDimension * 2) {
            sample *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
        val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOpts) ?: return null

        val maxSide = max(decoded.width, decoded.height)
        val scaled = if (maxSide > maxDimension) {
            val ratio = maxDimension.toFloat() / maxSide.toFloat()
            val w = max(1, (decoded.width * ratio).toInt())
            val h = max(1, (decoded.height * ratio).toInt())
            Bitmap.createScaledBitmap(decoded, w, h, true).also {
                if (it != decoded) decoded.recycle()
            }
        } else {
            decoded
        }

        var quality = 78
        var output: ByteArray
        while (true) {
            val baos = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, quality, baos)
            output = baos.toByteArray()
            if (output.size <= targetMaxBytes || quality <= 38) break
            quality -= 12
        }
        scaled.recycle()
        return output
    }

    fun decodeBase64ToBitmap(base64OrDataUri: String?): Bitmap? {
        if (base64OrDataUri.isNullOrBlank()) return null
        return try {
            val pureB64 = if (base64OrDataUri.startsWith("data:")) {
                base64OrDataUri.substringAfter("base64,", "")
            } else {
                base64OrDataUri
            }
            if (pureB64.isBlank()) return null
            val bytes = Base64.decode(pureB64, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } catch (_: Exception) {
            null
        }
    }

    fun decodeTextPreview(base64Data: String?): String? {
        if (base64Data.isNullOrBlank()) return null
        return try {
            val bytes = Base64.decode(base64Data, Base64.DEFAULT)
            String(bytes, Charsets.UTF_8).take(4000)
        } catch (_: Exception) {
            null
        }
    }

    suspend fun renderPdfPages(context: Context, base64Data: String, fileName: String, maxPages: Int = 12): Result<List<Bitmap>> =
        withContext(Dispatchers.IO) {
            try {
                val file = writeTempAttachmentFile(context, base64Data, fileName.ifBlank { "document.pdf" })
                val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
                val bitmaps = mutableListOf<Bitmap>()
                pfd.use { descriptor ->
                    PdfRenderer(descriptor).use { renderer ->
                        val pageCount = min(renderer.pageCount, maxPages)
                        for (i in 0 until pageCount) {
                            renderer.openPage(i).use { page ->
                                val scale = (1080f / max(1, page.width)).coerceIn(1f, 2.2f)
                                val width = max(1, (page.width * scale).toInt())
                                val height = max(1, (page.height * scale).toInt())
                                val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                                bmp.eraseColor(AndroidColor.WHITE)
                                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                bitmaps.add(bmp)
                            }
                        }
                    }
                }
                Result.success(bitmaps)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    fun openAttachmentExternally(
        context: Context,
        base64Data: String,
        fileName: String,
        mimeType: String?
    ): Result<Unit> {
        return try {
            val safeName = fileName.replace(Regex("[^a-zA-Z0-9._-]"), "_").ifBlank { "case_document" }
            val file = writeTempAttachmentFile(context, base64Data, safeName)
            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val resolvedMime = mimeType?.takeIf { it.isNotBlank() } ?: resolveMimeType(context, contentUri, safeName)
            val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(contentUri, resolvedMime)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val chooser = Intent.createChooser(viewIntent, "Open $safeName").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun writeTempAttachmentFile(context: Context, base64Data: String, fileName: String): File {
        val dir = File(context.cacheDir, "shared_docs").apply { mkdirs() }
        val safeName = fileName.replace(Regex("[^a-zA-Z0-9._-]"), "_").ifBlank { "attachment.bin" }
        val file = File(dir, "${System.currentTimeMillis()}_$safeName")
        val bytes = Base64.decode(base64Data, Base64.DEFAULT)
        FileOutputStream(file).use { it.write(bytes) }
        return file
    }

    fun formatFileSize(bytes: Long?): String {
        val b = bytes ?: return ""
        return when {
            b >= 1024 * 1024 -> String.format(java.util.Locale.US, "%.1f MB", b / (1024.0 * 1024.0))
            b >= 1024 -> "${b / 1024} KB"
            else -> "$b B"
        }
    }
}
