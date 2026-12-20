package com.example.auth

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.google.firebase.auth.FirebaseAuthActionCodeException
import com.google.firebase.auth.FirebaseAuthException
import java.net.URI
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

const val FIREBASE_AUTH_HOST_PRIMARY = "gen-lang-client-0915250513.firebaseapp.com"
const val FIREBASE_AUTH_HOST_SECONDARY = "gen-lang-client-0915250513.web.app"

val TRUSTED_FIREBASE_AUTH_HOSTS: Set<String> = setOf(
    FIREBASE_AUTH_HOST_PRIMARY,
    FIREBASE_AUTH_HOST_SECONDARY
)

const val EMAIL_RESEND_COOLDOWN_SECONDS = 60

enum class EmailActionMode(
    val wireValue: String,
    val displayTitle: String,
    val shortLabel: String
) {
    RESET_PASSWORD(
        wireValue = "resetPassword",
        displayTitle = "Reset Your Password",
        shortLabel = "Password Reset"
    ),
    VERIFY_EMAIL(
        wireValue = "verifyEmail",
        displayTitle = "Verify Email Address",
        shortLabel = "Email Verification"
    ),
    VERIFY_AND_CHANGE_EMAIL(
        wireValue = "verifyAndChangeEmail",
        displayTitle = "Confirm New Login Email",
        shortLabel = "Email Change"
    ),
    RECOVER_EMAIL(
        wireValue = "recoverEmail",
        displayTitle = "Recover Previous Email",
        shortLabel = "Email Recovery"
    ),
    SIGN_IN(
        wireValue = "signIn",
        displayTitle = "Email Sign-In Link",
        shortLabel = "Sign-In"
    ),
    UNKNOWN(
        wireValue = "",
        displayTitle = "Verify Email Link",
        shortLabel = "Verification"
    );

    companion object {
        fun fromWire(raw: String?): EmailActionMode {
            val clean = raw?.trim().orEmpty()
            return entries.firstOrNull {
                it.wireValue.isNotEmpty() && it.wireValue.equals(clean, ignoreCase = true)
            } ?: UNKNOWN
        }
    }
}

data class ParsedEmailActionLink(
    val mode: EmailActionMode,
    val oobCode: String,
    val continueUrl: String? = null,
    val apiKey: String? = null,
    val lang: String? = null,
    val sourceUrl: String? = null,
    val isRawCode: Boolean = false
)

enum class PasswordStrengthLevel {
    WEAK,
    FAIR,
    STRONG
}

data class PasswordStrengthEvaluation(
    val level: PasswordStrengthLevel,
    val score: Int,
    val label: String,
    val hint: String
)

fun evaluatePasswordStrength(password: String): PasswordStrengthEvaluation {
    if (password.isEmpty()) {
        return PasswordStrengthEvaluation(
            level = PasswordStrengthLevel.WEAK,
            score = 0,
            label = "Not entered",
            hint = "Use at least 8 characters with letters and numbers."
        )
    }
    var score = 0
    if (password.length >= 8) score += 1
    if (password.length >= 12) score += 1
    if (password.any { it.isLowerCase() } && password.any { it.isUpperCase() }) score += 1
    if (password.any { it.isDigit() }) score += 1
    if (password.any { !it.isLetterOrDigit() }) score += 1

    return when {
        password.length < 8 || score <= 1 -> PasswordStrengthEvaluation(
            level = PasswordStrengthLevel.WEAK,
            score = 1,
            label = "Weak",
            hint = "Add at least 8 characters with a mix of letters and numbers."
        )
        score <= 3 -> PasswordStrengthEvaluation(
            level = PasswordStrengthLevel.FAIR,
            score = 2,
            label = "Fair",
            hint = "Add uppercase letters or a symbol for stronger protection."
        )
        else -> PasswordStrengthEvaluation(
            level = PasswordStrengthLevel.STRONG,
            score = 3,
            label = "Strong",
            hint = "Great password strength for your account."
        )
    }
}

private val EMBEDDED_URL_REGEX = Regex("""https?://[^\s<>"']+""", RegexOption.IGNORE_CASE)
private val RAW_OOB_CODE_REGEX = Regex("""^[A-Za-z0-9_.\-=]{12,512}$""")

private fun decodeUrlComponent(value: String): String {
    return try {
        URLDecoder.decode(value, StandardCharsets.UTF_8.name())
    } catch (_: Exception) {
        value
    }
}

private fun parseQueryParams(query: String?): Map<String, String> {
    if (query.isNullOrBlank()) return emptyMap()
    val result = linkedMapOf<String, String>()
    query.split('&').forEach { pair ->
        if (pair.isBlank()) return@forEach
        val idx = pair.indexOf('=')
        val rawKey = if (idx >= 0) pair.substring(0, idx) else pair
        val rawVal = if (idx >= 0) pair.substring(idx + 1) else ""
        val key = decodeUrlComponent(rawKey).trim()
        val value = decodeUrlComponent(rawVal).trim()
        if (key.isNotEmpty() && value.isNotEmpty()) {
            result[key] = value
        }
    }
    return result
}

private fun extractCandidateUrl(rawInput: String): String? {
    val trimmed = rawInput.trim().trim('"', '\'', '<', '>', '(', ')')
    if (trimmed.startsWith("http://", ignoreCase = true) ||
        trimmed.startsWith("https://", ignoreCase = true)
    ) {
        return trimmed.substringBefore('\n').substringBefore('\r').trim()
    }
    return EMBEDDED_URL_REGEX.find(rawInput)?.value?.trimEnd('.', ',', ';', ')', '>')
}

private fun safeParseUri(rawUrl: String): URI? {
    return try {
        URI(rawUrl.trim())
    } catch (_: Exception) {
        try {
            URI(rawUrl.trim().replace(" ", "%20"))
        } catch (_: Exception) {
            null
        }
    }
}

private fun unwrapRedirectUrl(rawUrl: String, depth: Int = 0): String {
    if (depth >= 3) return rawUrl
    val uri = safeParseUri(rawUrl) ?: return rawUrl
    val host = uri.host?.lowercase().orEmpty()
    val params = parseQueryParams(uri.rawQuery)

    // Unwrap Gmail / Google redirect wrappers like https://www.google.com/url?q=https://...
    val isGoogleRedirect = (host == "www.google.com" || host == "google.com" || host.endsWith(".google.com")) &&
        (uri.path?.startsWith("/url") == true)
    if (isGoogleRedirect) {
        val inner = params["q"] ?: params["url"]
        if (!inner.isNullOrBlank() && inner.startsWith("http", ignoreCase = true)) {
            return unwrapRedirectUrl(inner, depth + 1)
        }
    }

    // Unwrap Microsoft Outlook SafeLinks wrapper if user forwards mail
    if (host.endsWith("safelinks.protection.outlook.com")) {
        val inner = params["url"]
        if (!inner.isNullOrBlank() && inner.startsWith("http", ignoreCase = true)) {
            return unwrapRedirectUrl(inner, depth + 1)
        }
    }

    // Unwrap Firebase nested link parameter (e.g., /__/auth/links?link=...)
    val nestedLink = params["link"]
    if (!nestedLink.isNullOrBlank() && nestedLink.startsWith("http", ignoreCase = true)) {
        val innerUri = safeParseUri(nestedLink)
        val innerParams = parseQueryParams(innerUri?.rawQuery)
        if (innerParams.containsKey("oobCode") || innerParams.containsKey("mode")) {
            return unwrapRedirectUrl(nestedLink, depth + 1)
        }
    }

    return rawUrl
}

fun isTrustedFirebaseActionUrl(rawUrl: String): Boolean {
    val candidate = extractCandidateUrl(rawUrl) ?: return false
    val unwrapped = unwrapRedirectUrl(candidate)
    val uri = safeParseUri(unwrapped) ?: return false
    val scheme = uri.scheme?.lowercase().orEmpty()
    val host = uri.host?.lowercase().orEmpty()
    val path = uri.path.orEmpty()
    return scheme == "https" &&
        host in TRUSTED_FIREBASE_AUTH_HOSTS &&
        (path.startsWith("/__/auth/action") || path.startsWith("/__/auth/links"))
}

/**
 * Parses a Firebase Authentication email action link (password reset, email verify, email change, recovery),
 * including Gmail/Google redirect wrappers, nested `link` parameters, or a raw copied `oobCode`.
 */
fun parseFirebaseEmailActionLink(rawInput: String): ParsedEmailActionLink? {
    val trimmed = rawInput.trim()
    if (trimmed.isEmpty()) return null

    val candidateUrl = extractCandidateUrl(trimmed)
    if (candidateUrl != null) {
        val resolvedUrl = unwrapRedirectUrl(candidateUrl)
        val uri = safeParseUri(resolvedUrl) ?: return null
        val host = uri.host?.lowercase().orEmpty()
        val path = uri.path.orEmpty()
        val params = parseQueryParams(uri.rawQuery)

        val oobCode = params["oobCode"]?.trim().orEmpty()
        if (oobCode.length < 8) {
            // Check nested continueUrl only if it directly contains oobCode
            val continueUrl = params["continueUrl"]?.trim().orEmpty()
            if (continueUrl.startsWith("http", ignoreCase = true) && continueUrl != resolvedUrl) {
                val nested = parseFirebaseEmailActionLink(continueUrl)
                if (nested != null) return nested
            }
            return null
        }

        // Accept trusted project domains or standard Firebase Auth hosting domains containing /__/auth/action
        val isFirebaseDomain = host in TRUSTED_FIREBASE_AUTH_HOSTS ||
            (host.endsWith(".firebaseapp.com") || host.endsWith(".web.app")) &&
            (path.startsWith("/__/auth/action") || path.startsWith("/__/auth/links"))
        if (!isFirebaseDomain) return null

        val mode = EmailActionMode.fromWire(params["mode"])
        return ParsedEmailActionLink(
            mode = mode,
            oobCode = oobCode,
            continueUrl = params["continueUrl"],
            apiKey = params["apiKey"],
            lang = params["lang"],
            sourceUrl = resolvedUrl,
            isRawCode = false
        )
    }

    // Fallback: user pasted raw oobCode directly
    val cleanCode = trimmed.trim('"', '\'', '`')
    if (!cleanCode.contains("://") && RAW_OOB_CODE_REGEX.matches(cleanCode)) {
        return ParsedEmailActionLink(
            mode = EmailActionMode.UNKNOWN,
            oobCode = cleanCode,
            isRawCode = true
        )
    }

    return null
}

fun isActionCodeExpiredOrUsedError(message: String?): Boolean {
    val lower = message?.lowercase().orEmpty()
    if (lower.isBlank()) return false
    return lower.contains("expired") ||
        lower.contains("already been used") ||
        lower.contains("already used") ||
        lower.contains("invalid_action_code") ||
        lower.contains("invalid-action-code") ||
        lower.contains("expired_action_code") ||
        lower.contains("expired-action-code") ||
        lower.contains("invalid_oob_code") ||
        lower.contains("expired_oob_code") ||
        lower.contains("action code")
}

fun isActionCodeExpiredOrUsedThrowable(error: Throwable): Boolean {
    var cursor: Throwable? = error
    var depth = 0
    while (cursor != null && depth < 5) {
        if (cursor is FirebaseAuthActionCodeException) return true
        val authCode = (cursor as? FirebaseAuthException)?.errorCode.orEmpty()
        if (authCode.equals("ERROR_EXPIRED_ACTION_CODE", ignoreCase = true) ||
            authCode.equals("ERROR_INVALID_ACTION_CODE", ignoreCase = true)
        ) {
            return true
        }
        if (isActionCodeExpiredOrUsedError(cursor.message)) return true
        cursor = cursor.cause
        depth++
    }
    return false
}

fun friendlyActionCodeFailureMessage(
    error: Throwable,
    mode: EmailActionMode = EmailActionMode.UNKNOWN
): String {
    if (isActionCodeExpiredOrUsedThrowable(error)) {
        val actionLabel = when (mode) {
            EmailActionMode.RESET_PASSWORD -> "password reset"
            EmailActionMode.VERIFY_EMAIL -> "email verification"
            EmailActionMode.VERIFY_AND_CHANGE_EMAIL -> "email change verification"
            EmailActionMode.RECOVER_EMAIL -> "email recovery"
            else -> "verification"
        }
        return "This $actionLabel link has expired or was already used.\n\n" +
            "Common causes:\n" +
            "• You clicked an older email after requesting a new link.\n" +
            "• The link is older than 1 hour.\n" +
            "• Gmail security scanning pre-opened the single-use link.\n\n" +
            "Tap \"Send Fresh Link\" below and open only the newest email (or long-press the link → Copy link address → Paste here)."
    }
    return error.localizedMessage?.takeIf { it.isNotBlank() }
        ?: error.message?.takeIf { it.isNotBlank() }
        ?: "Could not verify this email link. Please request a fresh link and try again."
}

/**
 * Opens the user's installed email inbox app (Gmail or default email app).
 * Falls back gracefully to Gmail webmail in the browser.
 */
fun openEmailInboxApp(context: Context): Result<Unit> {
    val emailAppIntent = Intent(Intent.ACTION_MAIN).apply {
        addCategory(Intent.CATEGORY_APP_EMAIL)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    try {
        context.startActivity(emailAppIntent)
        return Result.success(Unit)
    } catch (_: Exception) {
        // Fallback directly to Gmail package
    }

    try {
        val gmailIntent = context.packageManager.getLaunchIntentForPackage("com.google.android.gm")?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (gmailIntent != null) {
            context.startActivity(gmailIntent)
            return Result.success(Unit)
        }
    } catch (_: Exception) {
        // Fallback to webmail
    }

    return try {
        val webmailIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://mail.google.com")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(webmailIntent)
        Result.success(Unit)
    } catch (_: Exception) {
        Result.failure(
            IllegalStateException("No email app found on this device. Please open Gmail manually.")
        )
    }
}
