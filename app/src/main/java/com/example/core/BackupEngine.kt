package com.example.core

import android.content.Context
import android.net.Uri
import android.util.Base64
import com.example.data.BackupFrequency
import com.example.data.BackupScheduleConfig
import com.google.firebase.Timestamp
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

data class LocalBackupFileInfo(
    val fileName: String,
    val sizeBytes: Long,
    val lastModifiedMillis: Long,
    val encrypted: Boolean
)

data class ParsedBackupArchive(
    val formatVersion: String,
    val createdAtMillis: Long,
    val label: String,
    val backupType: String,
    val checksumSha256: String,
    val checksumVerified: Boolean,
    val encryptedSource: Boolean,
    val collections: Map<String, Map<String, Map<String, Any?>>>,
    val verificationDocsByAdvocate: Map<String, Map<String, Map<String, Any?>>>,
    val milestonesByEnquiry: Map<String, Map<String, Map<String, Any?>>>,
    val disputeEntriesByDispute: Map<String, Map<String, Map<String, Any?>>> = emptyMap(),
    val totalRecords: Int
)

/**
 * Enterprise Backup & Recovery Engine for Super Admin.
 *
 * Security & Compliance guarantees:
 * - Zero storage permissions required: uses app-private `filesDir/admin_backups` for rolling
 *   on-device copies and Android Storage Access Framework (SAF) URIs for user-chosen exports/imports.
 * - Preserves exact Firestore data types (Timestamp, Long, Double, Boolean, List, Map) using
 *   typed JSON markers so restored records pass strict Firestore Security Rules validation.
 * - Computes a deterministic SHA-256 integrity checksum over the canonical payload and verifies it
 *   before any restore operation writes to Firestore.
 * - Supports optional AES-256-GCM passphrase encryption (PBKDF2WithHmacSHA256, 120k iterations,
 *   random 16-byte salt, random 12-byte IV, 128-bit authentication tag) for portable `.enc.json` files.
 */
object BackupEngine {

    private const val BACKUP_DIR_NAME = "admin_backups"
    private const val ARCHIVE_FORMAT_PLAIN = "JSON_SHA256_V1"
    private const val ARCHIVE_FORMAT_ENCRYPTED = "AES256_GCM_V1"
    private const val PBKDF2_ITERATIONS = 120_000
    private const val KEY_BITS = 256
    private const val GCM_TAG_BITS = 128
    private const val TYPE_MARKER_KEY = "__fs_type"
    private const val TYPE_TIMESTAMP = "timestamp"

    private fun backupDir(context: Context): File {
        val dir = File(context.filesDir, BACKUP_DIR_NAME)
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun generateBackupFileName(label: String, encrypted: Boolean): String {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.ENGLISH).format(Date())
        val safeLabel = label.trim()
            .replace(Regex("[^A-Za-z0-9_\\-]"), "_")
            .replace(Regex("_+"), "_")
            .trim('_')
            .take(28)
            .ifBlank { "backup" }
        val ext = if (encrypted) "enc.json" else "json"
        return "HireAdvocate_${safeLabel}_$stamp.$ext"
    }

    // ==================== CANONICAL FIRESTORE <-> JSON CONVERSION ====================

    fun toJsonValue(value: Any?): Any {
        return when (value) {
            null -> JSONObject.NULL
            is Timestamp -> JSONObject().apply {
                put(TYPE_MARKER_KEY, TYPE_TIMESTAMP)
                put("sec", value.seconds)
                put("nano", value.nanoseconds)
            }
            is Map<*, *> -> {
                val obj = JSONObject()
                val sortedKeys = value.keys.mapNotNull { it?.toString() }.sorted()
                for (k in sortedKeys) {
                    obj.put(k, toJsonValue(value[k]))
                }
                obj
            }
            is List<*> -> {
                val arr = JSONArray()
                for (item in value) {
                    arr.put(toJsonValue(item))
                }
                arr
            }
            is Boolean, is Int, is Long, is Double, is String -> value
            is Float -> value.toDouble()
            else -> value.toString()
        }
    }

    fun fromJsonValue(value: Any?): Any? {
        return when (value) {
            null, JSONObject.NULL -> null
            is JSONObject -> {
                if (value.optString(TYPE_MARKER_KEY) == TYPE_TIMESTAMP && value.has("sec")) {
                    Timestamp(value.getLong("sec"), value.optInt("nano", 0))
                } else {
                    val map = linkedMapOf<String, Any?>()
                    val keys = value.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        map[k] = fromJsonValue(value.get(k))
                    }
                    map
                }
            }
            is JSONArray -> {
                val list = mutableListOf<Any?>()
                for (i in 0 until value.length()) {
                    list.add(fromJsonValue(value.get(i)))
                }
                list
            }
            is Int -> value.toLong()
            else -> value
        }
    }

    /**
     * Builds a canonical JSON backup envelope with embedded SHA-256 integrity checksum.
     * Returns Pair(finalJsonString, checksumSha256).
     */
    fun buildBackupArchiveJson(
        label: String,
        backupType: String,
        createdByEmail: String,
        includedTables: List<String>,
        collections: Map<String, Map<String, Map<String, Any?>>>,
        verificationDocsByAdvocate: Map<String, Map<String, Map<String, Any?>>>,
        milestonesByEnquiry: Map<String, Map<String, Map<String, Any?>>>,
        disputeEntriesByDispute: Map<String, Map<String, Map<String, Any?>>> = emptyMap()
    ): Pair<String, String> {
        val dataObj = JSONObject()

        val collectionsObj = JSONObject()
        for (colName in collections.keys.sorted()) {
            val docsMap = collections[colName].orEmpty()
            val docsObj = JSONObject()
            for (docId in docsMap.keys.sorted()) {
                docsObj.put(docId, toJsonValue(docsMap[docId]))
            }
            collectionsObj.put(colName, docsObj)
        }
        dataObj.put("collections", collectionsObj)

        val subObj = JSONObject()
        val verifRoot = JSONObject()
        for (advId in verificationDocsByAdvocate.keys.sorted()) {
            val docs = verificationDocsByAdvocate[advId].orEmpty()
            val dObj = JSONObject()
            for (docId in docs.keys.sorted()) {
                dObj.put(docId, toJsonValue(docs[docId]))
            }
            verifRoot.put(advId, dObj)
        }
        subObj.put("advocate_verification_docs", verifRoot)

        val msRoot = JSONObject()
        for (enqId in milestonesByEnquiry.keys.sorted()) {
            val docs = milestonesByEnquiry[enqId].orEmpty()
            val dObj = JSONObject()
            for (docId in docs.keys.sorted()) {
                dObj.put(docId, toJsonValue(docs[docId]))
            }
            msRoot.put(enqId, dObj)
        }
        subObj.put("enquiry_milestones", msRoot)

        if (disputeEntriesByDispute.isNotEmpty()) {
            val dispRoot = JSONObject()
            for (dispId in disputeEntriesByDispute.keys.sorted()) {
                val docs = disputeEntriesByDispute[dispId].orEmpty()
                val dObj = JSONObject()
                for (docId in docs.keys.sorted()) {
                    dObj.put(docId, toJsonValue(docs[docId]))
                }
                dispRoot.put(dispId, dObj)
            }
            subObj.put("dispute_entries", dispRoot)
        }
        dataObj.put("subcollections", subObj)

        val canonicalDataStr = dataObj.toString()
        val checksum = SecurityEngine.sha256Hex(canonicalDataStr)

        val root = JSONObject().apply {
            put("app", "HireAdvocate")
            put("format", ARCHIVE_FORMAT_PLAIN)
            put("createdAtMillis", System.currentTimeMillis())
            put("label", label)
            put("backupType", backupType)
            put("createdByEmail", createdByEmail)
            put("bsaPrivilegeNote", "Attorney-client privileged chats & case documents excluded per BSA s.132")
            put("includedTables", JSONArray(includedTables))
            put("checksumSha256", checksum)
            put("data", dataObj)
        }
        return root.toString() to checksum
    }

    /**
     * Parses and cryptographically verifies a plain or AES-256-GCM encrypted backup archive.
     */
    fun parseAndVerifyBackupArchive(
        rawContent: String,
        passphrase: String? = null
    ): Result<ParsedBackupArchive> {
        return try {
            val trimmed = rawContent.trim()
            if (trimmed.isEmpty()) {
                return Result.failure(IllegalArgumentException("Backup file is empty."))
            }
            val outer = JSONObject(trimmed)
            val format = outer.optString("format", "")
            val wasEncrypted = format == ARCHIVE_FORMAT_ENCRYPTED

            val plainJsonStr = if (wasEncrypted) {
                if (passphrase.isNullOrBlank()) {
                    return Result.failure(IllegalArgumentException("This backup is AES-256 encrypted. Please enter the decryption passphrase."))
                }
                decryptBackupEnvelope(outer, passphrase)
            } else {
                trimmed
            }

            val root = JSONObject(plainJsonStr)
            if (root.optString("app") != "HireAdvocate" || !root.has("data")) {
                return Result.failure(IllegalArgumentException("Invalid archive format: not a Hire Advocate backup file."))
            }

            val dataObj = root.getJSONObject("data")
            val storedChecksum = root.optString("checksumSha256", "")
            val recomputedChecksum = SecurityEngine.sha256Hex(dataObj.toString())
            val checksumVerified = storedChecksum.length == 64 && storedChecksum.equals(recomputedChecksum, ignoreCase = true)

            val collections = linkedMapOf<String, Map<String, Map<String, Any?>>>()
            var totalCount = 0

            val colsObj = dataObj.optJSONObject("collections")
            if (colsObj != null) {
                val colNames = colsObj.keys()
                while (colNames.hasNext()) {
                    val col = colNames.next()
                    val docsObj = colsObj.optJSONObject(col) ?: continue
                    val docsMap = linkedMapOf<String, Map<String, Any?>>()
                    val docIds = docsObj.keys()
                    while (docIds.hasNext()) {
                        val docId = docIds.next()
                        val rawDoc = fromJsonValue(docsObj.optJSONObject(docId))
                        @Suppress("UNCHECKED_CAST")
                        val docMap = rawDoc as? Map<String, Any?> ?: continue
                        docsMap[docId] = docMap
                        totalCount++
                    }
                    collections[col] = docsMap
                }
            }

            val verifByAdv = linkedMapOf<String, Map<String, Map<String, Any?>>>()
            val msByEnq = linkedMapOf<String, Map<String, Map<String, Any?>>>()
            val entriesByDispute = linkedMapOf<String, Map<String, Map<String, Any?>>>()
            val subObj = dataObj.optJSONObject("subcollections")
            if (subObj != null) {
                val verifRoot = subObj.optJSONObject("advocate_verification_docs")
                if (verifRoot != null) {
                    val advIds = verifRoot.keys()
                    while (advIds.hasNext()) {
                        val advId = advIds.next()
                        val docsObj = verifRoot.optJSONObject(advId) ?: continue
                        val dMap = linkedMapOf<String, Map<String, Any?>>()
                        val docIds = docsObj.keys()
                        while (docIds.hasNext()) {
                            val dId = docIds.next()
                            @Suppress("UNCHECKED_CAST")
                            val docMap = fromJsonValue(docsObj.optJSONObject(dId)) as? Map<String, Any?> ?: continue
                            dMap[dId] = docMap
                            totalCount++
                        }
                        if (dMap.isNotEmpty()) verifByAdv[advId] = dMap
                    }
                }
                val msRoot = subObj.optJSONObject("enquiry_milestones")
                if (msRoot != null) {
                    val enqIds = msRoot.keys()
                    while (enqIds.hasNext()) {
                        val enqId = enqIds.next()
                        val docsObj = msRoot.optJSONObject(enqId) ?: continue
                        val dMap = linkedMapOf<String, Map<String, Any?>>()
                        val docIds = docsObj.keys()
                        while (docIds.hasNext()) {
                            val dId = docIds.next()
                            @Suppress("UNCHECKED_CAST")
                            val docMap = fromJsonValue(docsObj.optJSONObject(dId)) as? Map<String, Any?> ?: continue
                            dMap[dId] = docMap
                            totalCount++
                        }
                        if (dMap.isNotEmpty()) msByEnq[enqId] = dMap
                    }
                }
                val dispRoot = subObj.optJSONObject("dispute_entries")
                if (dispRoot != null) {
                    val dispIds = dispRoot.keys()
                    while (dispIds.hasNext()) {
                        val dispId = dispIds.next()
                        val docsObj = dispRoot.optJSONObject(dispId) ?: continue
                        val dMap = linkedMapOf<String, Map<String, Any?>>()
                        val docIds = docsObj.keys()
                        while (docIds.hasNext()) {
                            val dId = docIds.next()
                            @Suppress("UNCHECKED_CAST")
                            val docMap = fromJsonValue(docsObj.optJSONObject(dId)) as? Map<String, Any?> ?: continue
                            dMap[dId] = docMap
                            totalCount++
                        }
                        if (dMap.isNotEmpty()) entriesByDispute[dispId] = dMap
                    }
                }
            }

            Result.success(
                ParsedBackupArchive(
                    formatVersion = root.optString("format", ARCHIVE_FORMAT_PLAIN),
                    createdAtMillis = root.optLong("createdAtMillis", 0L),
                    label = root.optString("label", "Imported Backup"),
                    backupType = root.optString("backupType", "IMPORTED_FILE"),
                    checksumSha256 = storedChecksum,
                    checksumVerified = checksumVerified,
                    encryptedSource = wasEncrypted,
                    collections = collections,
                    verificationDocsByAdvocate = verifByAdv,
                    milestonesByEnquiry = msByEnq,
                    disputeEntriesByDispute = entriesByDispute,
                    totalRecords = totalCount
                )
            )
        } catch (e: Exception) {
            Result.failure(Exception(e.localizedMessage ?: "Failed to read or decrypt backup archive."))
        }
    }

    // ==================== OPTIONAL AES-256-GCM ENCRYPTION ====================

    private fun deriveAesKey(passphrase: String, salt: ByteArray): SecretKeySpec {
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, PBKDF2_ITERATIONS, KEY_BITS)
        return try {
            val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            SecretKeySpec(factory.generateSecret(spec).encoded, "AES")
        } finally {
            spec.clearPassword()
        }
    }

    fun encryptBackupPayload(plainJson: String, passphrase: String): String {
        val random = SecureRandom()
        val salt = ByteArray(16).also { random.nextBytes(it) }
        val iv = ByteArray(12).also { random.nextBytes(it) }
        val key = deriveAesKey(passphrase, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        val ciphertext = cipher.doFinal(plainJson.toByteArray(Charsets.UTF_8))

        return JSONObject().apply {
            put("app", "HireAdvocate")
            put("format", ARCHIVE_FORMAT_ENCRYPTED)
            put("kdf", "PBKDF2WithHmacSHA256")
            put("iterations", PBKDF2_ITERATIONS)
            put("saltB64", Base64.encodeToString(salt, Base64.NO_WRAP))
            put("ivB64", Base64.encodeToString(iv, Base64.NO_WRAP))
            put("ciphertextB64", Base64.encodeToString(ciphertext, Base64.NO_WRAP))
        }.toString()
    }

    private fun decryptBackupEnvelope(envelope: JSONObject, passphrase: String): String {
        val salt = Base64.decode(envelope.getString("saltB64"), Base64.NO_WRAP)
        val iv = Base64.decode(envelope.getString("ivB64"), Base64.NO_WRAP)
        val ciphertext = Base64.decode(envelope.getString("ciphertextB64"), Base64.NO_WRAP)
        val key = deriveAesKey(passphrase, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        return try {
            String(cipher.doFinal(ciphertext), Charsets.UTF_8)
        } catch (_: Exception) {
            throw IllegalArgumentException("Incorrect passphrase or tampered encrypted backup file.")
        }
    }

    // ==================== APP-PRIVATE ROLLING LOCAL ARCHIVE ====================

    fun saveLocalBackupFile(context: Context, fileName: String, content: String): Result<File> {
        return try {
            val safeName = File(fileName).name
            val file = File(backupDir(context), safeName)
            file.writeText(content, Charsets.UTF_8)
            Result.success(file)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun listLocalBackupFiles(context: Context): List<LocalBackupFileInfo> {
        val dir = backupDir(context)
        return dir.listFiles()
            ?.filter { it.isFile && (it.name.endsWith(".json") || it.name.endsWith(".enc.json")) }
            ?.sortedByDescending { it.lastModified() }
            ?.map {
                LocalBackupFileInfo(
                    fileName = it.name,
                    sizeBytes = it.length(),
                    lastModifiedMillis = it.lastModified(),
                    encrypted = it.name.endsWith(".enc.json")
                )
            }
            ?: emptyList()
    }

    fun readLocalBackupFile(context: Context, fileName: String): Result<String> {
        return try {
            val safeName = File(fileName).name
            val file = File(backupDir(context), safeName)
            if (!file.exists()) return Result.failure(IllegalArgumentException("Local backup file not found."))
            Result.success(file.readText(Charsets.UTF_8))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun deleteLocalBackupFile(context: Context, fileName: String): Boolean {
        val safeName = File(fileName).name
        val file = File(backupDir(context), safeName)
        return file.exists() && file.delete()
    }

    fun pruneLocalBackups(context: Context, maxKeep: Int) {
        val limit = maxKeep.coerceIn(1, 50)
        val files = backupDir(context).listFiles()
            ?.filter { it.isFile && it.name.endsWith(".json") }
            ?.sortedByDescending { it.lastModified() }
            ?: return
        if (files.size > limit) {
            files.drop(limit).forEach { runCatching { it.delete() } }
        }
    }

    // ==================== ZERO-PERMISSION SAF IMPORT / EXPORT ====================

    fun writeBackupToUri(context: Context, uri: Uri, content: String): Result<Unit> {
        return try {
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(content.toByteArray(Charsets.UTF_8))
                out.flush()
            } ?: return Result.failure(IllegalStateException("Unable to open destination file for writing."))
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun readBackupFromUri(context: Context, uri: Uri): Result<String> {
        return try {
            val text = context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                ?: return Result.failure(IllegalStateException("Unable to open selected backup file."))
            Result.success(text)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // ==================== SCHEDULE & RETENTION CALCULATOR ====================

    fun computeNextScheduledTimeMillis(
        frequency: BackupFrequency,
        hour24: Int,
        minute: Int,
        fromMillis: Long = System.currentTimeMillis()
    ): Long {
        if (frequency == BackupFrequency.MANUAL_ONLY) return 0L
        val cal = Calendar.getInstance().apply {
            timeInMillis = fromMillis
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return when (frequency) {
            BackupFrequency.EVERY_12_HOURS -> fromMillis + frequency.intervalMillis
            BackupFrequency.DAILY -> {
                cal.set(Calendar.HOUR_OF_DAY, hour24.coerceIn(0, 23))
                cal.set(Calendar.MINUTE, minute.coerceIn(0, 59))
                if (cal.timeInMillis <= fromMillis) {
                    cal.add(Calendar.DAY_OF_YEAR, 1)
                }
                cal.timeInMillis
            }
            BackupFrequency.WEEKLY -> {
                cal.set(Calendar.HOUR_OF_DAY, hour24.coerceIn(0, 23))
                cal.set(Calendar.MINUTE, minute.coerceIn(0, 59))
                if (cal.timeInMillis <= fromMillis) {
                    cal.add(Calendar.DAY_OF_YEAR, 7)
                }
                cal.timeInMillis
            }
            BackupFrequency.MONTHLY -> {
                cal.set(Calendar.HOUR_OF_DAY, hour24.coerceIn(0, 23))
                cal.set(Calendar.MINUTE, minute.coerceIn(0, 59))
                if (cal.timeInMillis <= fromMillis) {
                    cal.add(Calendar.MONTH, 1)
                }
                cal.timeInMillis
            }
            BackupFrequency.MANUAL_ONLY -> 0L
        }
    }

    fun isScheduleDue(config: BackupScheduleConfig, nowMillis: Long = System.currentTimeMillis()): Boolean {
        if (!config.enabled) return false
        val freq = BackupFrequency.fromWire(config.frequency)
        if (freq == BackupFrequency.MANUAL_ONLY) return false
        if (config.nextScheduledAtMillis > 0L && nowMillis >= config.nextScheduledAtMillis) return true
        val lastRunMillis = config.lastRunAt?.toDate()?.time ?: return true
        return (nowMillis - lastRunMillis) >= freq.intervalMillis
    }

    fun formatByteSize(bytes: Long): String {
        return when {
            bytes < 1024L -> "$bytes B"
            bytes < 1024L * 1024L -> String.format(Locale.ENGLISH, "%.1f KB", bytes / 1024.0)
            else -> String.format(Locale.ENGLISH, "%.2f MB", bytes / (1024.0 * 1024.0))
        }
    }
}
