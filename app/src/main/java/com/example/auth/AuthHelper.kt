package com.example.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.Credential
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.example.data.AdminAuthSecurityState
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.ActionCodeEmailInfo
import com.google.firebase.auth.ActionCodeResult
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthActionCodeException
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import com.google.firebase.auth.userProfileChangeRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.security.MessageDigest

const val BOOTSTRAPPED_ADMIN_EMAIL = "marutinandancheritabletrustb@gmail.com"

tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    trySend(currentUser)
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

private fun resolveDefaultWebClientId(context: Context): String? {
    val resId = context.resources.getIdentifier("default_web_client_id", "string", context.packageName)
    return if (resId != 0) context.getString(resId).takeIf { it.isNotBlank() } else null
}

@Suppress("DEPRECATION")
private fun getAppSigningSha1(context: Context): String {
    return try {
        val pm = context.packageManager
        val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
                .signingInfo?.apkContentsSigners
        } else {
            pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES).signatures
        }
        val certBytes = signatures?.firstOrNull()?.toByteArray() ?: return "unavailable"
        val digest = MessageDigest.getInstance("SHA-1").digest(certBytes)
        digest.joinToString(":") { "%02X".format(it) }
    } catch (_: Exception) {
        "unavailable"
    }
}

private suspend fun exchangeGoogleCredentialForFirebase(cred: Credential): Result<FirebaseUser> {
    return try {
        if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
            val googleCred = GoogleIdTokenCredential.createFrom(cred.data)
            val authResult = withContext(NonCancellable) {
                Firebase.auth.signInWithCredential(
                    GoogleAuthProvider.getCredential(googleCred.idToken, null)
                ).await()
            }
            val user = authResult.user ?: Firebase.auth.currentUser
            if (user != null) {
                // Warm the JWT ID token before returning so Firestore listeners do not race ahead with a missing token
                withTimeoutOrNull(5_000L) {
                    runCatching { user.getIdToken(false).await() }
                }
                Result.success(user)
            } else {
                Result.failure(IllegalStateException("Firebase returned a null user after Google Sign-In."))
            }
        } else {
            Result.failure(IllegalStateException("Unexpected credential type: ${cred.type}"))
        }
    } catch (e: Exception) {
        Result.failure(e)
    }
}

// 1. Silent Auto-Sign-In on Startup (single GetGoogleIdOption per request)
fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: (FirebaseUser) -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope
) {
    val existing = Firebase.auth.currentUser
    if (existing != null) {
        onAuthSuccess(existing)
        return
    }
    if (Build.FINGERPRINT.equals("robolectric", ignoreCase = true)) {
        onUnauthenticated()
        return
    }
    val clientId = resolveDefaultWebClientId(context) ?: run {
        onUnauthenticated()
        return
    }
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()
    scope.launch {
        try {
            val activityContext = context.findActivity() ?: context
            val cred = withTimeoutOrNull(2_500L) {
                credentialManager.getCredential(activityContext, request).credential
            } ?: run {
                onUnauthenticated()
                return@launch
            }
            exchangeGoogleCredentialForFirebase(cred)
                .onSuccess { onAuthSuccess(it) }
                .onFailure { onUnauthenticated() }
        } catch (_: Exception) {
            onUnauthenticated()
        }
    }
}

// 2. Interactive Google Sign-In Button (single GetSignInWithGoogleOption per request, with OEM fallback)
@Composable
fun GoogleSignInButton(
    label: String,
    enabled: Boolean = true,
    onAuthSuccess: (FirebaseUser) -> Unit,
    onAuthError: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    var isLoading by remember { mutableStateOf(false) }

    Button(
        onClick = {
            isLoading = true
            onGoogleSignInClicked(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = { user ->
                    isLoading = false
                    onAuthSuccess(user)
                },
                onAuthError = { msg ->
                    isLoading = false
                    onAuthError(msg)
                },
                scope = scope,
                onAuthCancelled = { msg ->
                    isLoading = false
                    if (!msg.isNullOrBlank()) {
                        onAuthError(msg)
                    }
                }
            )
        },
        enabled = enabled && !isLoading,
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary
        ),
        modifier = modifier
            .fillMaxWidth()
            .height(54.dp)
            .testTag("google_sign_in_button")
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(22.dp),
                color = MaterialTheme.colorScheme.onPrimary,
                strokeWidth = 2.dp
            )
        } else {
            Icon(
                imageVector = Icons.Filled.AccountCircle,
                contentDescription = null,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(text = label, style = MaterialTheme.typography.labelLarge)
        }
    }
}

fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: (FirebaseUser) -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: (String?) -> Unit = {}
) {
    val clientId = resolveDefaultWebClientId(context) ?: run {
        onAuthError("Google Sign-In configuration missing (default_web_client_id). Ensure app/google-services.json was included in the build.")
        return
    }
    val activityContext = context.findActivity()
    if (activityContext == null) {
        onAuthError("Unable to locate active screen for Google Sign-In. Please restart the app.")
        return
    }

    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val primaryRequest = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()

    scope.launch {
        try {
            val response = try {
                credentialManager.getCredential(activityContext, primaryRequest)
            } catch (primaryErr: NoCredentialException) {
                // Fallback for OEM Play Services builds where GetSignInWithGoogleOption returns NoCredential
                val fallbackOption = GetGoogleIdOption.Builder()
                    .setFilterByAuthorizedAccounts(false)
                    .setServerClientId(clientId)
                    .build()
                val fallbackRequest = GetCredentialRequest.Builder()
                    .addCredentialOption(fallbackOption)
                    .build()
                credentialManager.getCredential(activityContext, fallbackRequest)
            }

            exchangeGoogleCredentialForFirebase(response.credential)
                .onSuccess { user -> onAuthSuccess(user) }
                .onFailure { err ->
                    Log.e("Auth", "Firebase signInWithCredential failed", err)
                    onAuthError(formatAuthError(context, err))
                }
        } catch (e: GetCredentialCancellationException) {
            val raw = e.errorMessage?.toString() ?: e.message.orEmpty()
            Log.w("Auth", "Google Sign-In cancelled/dismissed: $raw", e)
            // Only stay silent if the user explicitly tapped Cancel/Back; surface Play Services/SHA-1 errors
            val lower = raw.lowercase()
            val isDeveloperOrConfigError = lower.contains("developer") ||
                lower.contains("28444") ||
                lower.contains("16:") ||
                lower.contains("10:") ||
                lower.contains("caller") ||
                lower.contains("reauth") ||
                lower.contains("sha") ||
                lower.contains("signature") ||
                lower.contains("not configured")
            if (isDeveloperOrConfigError) {
                onAuthCancelled(formatAuthError(context, e))
            } else {
                onAuthCancelled("Sign-in did not complete (${raw.ifBlank { "dismissed" }}). If you selected an account and returned here, check APK SHA-1: ${getAppSigningSha1(context)}")
            }
        } catch (e: GetCredentialException) {
            Log.e("Auth", "Credential Manager error: ${e.type} - ${e.errorMessage}", e)
            onAuthError(formatAuthError(context, e))
        } catch (e: Exception) {
            Log.e("Auth", "Google Sign-In failed", e)
            onAuthError(formatAuthError(context, e))
        }
    }
}

private fun formatAuthError(context: Context, error: Throwable): String {
    val msg = error.localizedMessage ?: error.message ?: "Google Sign-In failed."
    val lower = msg.lowercase()
    return if (lower.contains("28444") || lower.contains("developer") || lower.contains("10:") || lower.contains("16:") || lower.contains("sha")) {
        "Google Sign-In rejected this APK's signing fingerprint.\nAPK SHA-1: ${getAppSigningSha1(context)}\nRegister this SHA-1 in Firebase Console (or sign with the project debug keystore) and rebuild.\nDetails: $msg"
    } else {
        "$msg (APK SHA-1: ${getAppSigningSha1(context)})"
    }
}

// 3. Safe Sign-Out using NonCancellable to avoid teardown race into PERMISSION_DENIED
fun signOut(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onSignOutStarting: () -> Unit = {},
    onSignOutComplete: () -> Unit = {}
) {
    // Clear UI session references before revoking Firebase auth to prevent active listeners firing PERMISSION_DENIED during teardown
    onSignOutStarting()
    scope.launch {
        withContext(NonCancellable) {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w("Auth", "Failed to clear credential state: ${e.message}")
            } finally {
                Firebase.auth.signOut()
                onSignOutComplete()
            }
        }
    }
}

// ==================== EMAIL/PASSWORD LOGIN, CREDENTIAL LINKING & ADMIN SELF-SERVICE ====================

class RecentLoginRequiredException(message: String) : IllegalStateException(message)

class SessionExpiredAfterSecurityChangeException(message: String) : IllegalStateException(message)

data class EmailVerificationDispatchResult(
    val email: String,
    val alreadyVerified: Boolean
)

private val STRICT_EMAIL_REGEX = Regex("^[A-Za-z0-9+_.\\-]+@[A-Za-z0-9.\\-]+\\.[A-Za-z]{2,}$")

fun isValidEmailAddress(email: String): Boolean {
    val clean = email.trim()
    return clean.length in 5..150 && STRICT_EMAIL_REGEX.matches(clean)
}

fun isTokenInvalidatedAuthException(error: Throwable): Boolean {
    if (error is SessionExpiredAfterSecurityChangeException) return true
    val authCode = (error as? FirebaseAuthException)?.errorCode.orEmpty()
    if (authCode.equals("ERROR_USER_TOKEN_EXPIRED", ignoreCase = true) ||
        authCode.equals("ERROR_INVALID_USER_TOKEN", ignoreCase = true) ||
        authCode.equals("ERROR_USER_NOT_FOUND", ignoreCase = true)
    ) {
        return true
    }
    return error is FirebaseAuthInvalidUserException &&
        error.errorCode.equals("ERROR_USER_TOKEN_EXPIRED", ignoreCase = true)
}

fun mapFirebaseAuthException(
    error: Throwable,
    fallback: String = "Authentication operation failed.",
    duringCurrentPasswordCheck: Boolean = false
): String {
    if (error is RecentLoginRequiredException || error is FirebaseAuthRecentLoginRequiredException) {
        return "For your security, please re-authenticate before changing email or password."
    }
    if (error is SessionExpiredAfterSecurityChangeException || isTokenInvalidatedAuthException(error)) {
        return "Your email verification or security change expired the current session token. Please sign out and sign back in with your updated email."
    }
    if (error is FirebaseTooManyRequestsException) {
        return "Too many verification or sign-in attempts. Please wait a few minutes and try again."
    }
    val authEx = error as? FirebaseAuthException
    val code = authEx?.errorCode.orEmpty()
    val raw = error.localizedMessage ?: error.message ?: fallback
    return when {
        code.equals("ERROR_OPERATION_NOT_ALLOWED", ignoreCase = true) ||
            raw.contains("OPERATION_NOT_ALLOWED", ignoreCase = true) ->
            "Email/Password login or update is disabled in Firebase Console → Authentication → Sign-in method."
        code.equals("ERROR_WRONG_PASSWORD", ignoreCase = true) ||
            code.equals("ERROR_INVALID_CREDENTIAL", ignoreCase = true) ->
            if (duringCurrentPasswordCheck) {
                "Current password is incorrect. Please check and try again."
            } else {
                "Incorrect email or password. Please verify your credentials or tap Forgot Password."
            }
        code.equals("ERROR_USER_NOT_FOUND", ignoreCase = true) ->
            "No password login exists for this email yet. Try Sign in with Google or ask an Admin to provision your account."
        code.equals("ERROR_USER_DISABLED", ignoreCase = true) ->
            "This Firebase account has been disabled by an administrator."
        code.equals("ERROR_EMAIL_ALREADY_IN_USE", ignoreCase = true) ||
            error is FirebaseAuthUserCollisionException ->
            "An account with this email already exists in Firebase Authentication."
        code.equals("ERROR_WEAK_PASSWORD", ignoreCase = true) ->
            "Password is too weak. Use at least 8 characters with letters and numbers."
        code.equals("ERROR_INVALID_EMAIL", ignoreCase = true) ->
            "Please enter a valid email address."
        code.equals("ERROR_CREDENTIAL_ALREADY_IN_USE", ignoreCase = true) ->
            "This credential is already linked to another Firebase account."
        code.equals("ERROR_PROVIDER_ALREADY_LINKED", ignoreCase = true) ->
            "Email/Password login is already linked to your account."
        code.equals("ERROR_TOO_MANY_REQUESTS", ignoreCase = true) ->
            "Too many requests sent to Firebase Auth. Wait a few minutes before retrying."
        code.equals("ERROR_INVALID_ACTION_CODE", ignoreCase = true) ||
            code.equals("ERROR_EXPIRED_ACTION_CODE", ignoreCase = true) ||
            error is FirebaseAuthActionCodeException ->
            "This email link has expired or was already used (older email, 1-hour expiry, or Gmail pre-scan). Request a fresh link and open only the newest email, or paste the copied link inside the app."
        code.equals("ERROR_CREDENTIAL_TOO_OLD_LOGIN_AGAIN", ignoreCase = true) ||
            code.equals("ERROR_REQUIRES_RECENT_LOGIN", ignoreCase = true) ->
            "For your security, please re-authenticate before changing email or password."
        else -> raw
    }
}

fun readCurrentAdminSecurityState(user: FirebaseUser? = Firebase.auth.currentUser): AdminAuthSecurityState {
    if (user == null) return AdminAuthSecurityState()
    val providerIds = user.providerData.map { it.providerId }.toSet()
    val email = user.email.orEmpty()
    return AdminAuthSecurityState(
        uid = user.uid,
        authEmail = email,
        displayName = user.displayName.orEmpty(),
        isEmailVerified = user.isEmailVerified,
        isGoogleLinked = GoogleAuthProvider.PROVIDER_ID in providerIds,
        isPasswordLinked = EmailAuthProvider.PROVIDER_ID in providerIds,
        isPrimaryAdmin = email.equals(BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true) && user.isEmailVerified,
        lastAuthSyncAtMillis = System.currentTimeMillis()
    )
}

suspend fun signInWithEmailPassword(email: String, password: String): Result<FirebaseUser> {
    return try {
        val cleanEmail = email.trim()
        require(isValidEmailAddress(cleanEmail)) { "Enter a valid email address." }
        require(password.length >= 6) { "Enter your password (at least 6 characters)." }
        val result = withContext(NonCancellable) {
            Firebase.auth.signInWithEmailAndPassword(cleanEmail, password).await()
        }
        val user = result.user ?: Firebase.auth.currentUser
            ?: return Result.failure(IllegalStateException("Signed in user missing."))
        withTimeoutOrNull(5_000L) {
            runCatching { user.getIdToken(false).await() }
        }
        Result.success(user)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(IllegalStateException(mapFirebaseAuthException(e, "Email sign-in failed."), e))
    }
}

suspend fun sendPasswordResetEmailTo(email: String): Result<Unit> {
    return try {
        val cleanEmail = email.trim()
        require(isValidEmailAddress(cleanEmail)) { "Enter a valid email address." }
        Firebase.auth.sendPasswordResetEmail(cleanEmail).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(IllegalStateException(mapFirebaseAuthException(e, "Failed to send password reset email."), e))
    }
}

suspend fun sendCurrentEmailVerification(): Result<EmailVerificationDispatchResult> {
    return try {
        val user = Firebase.auth.currentUser ?: return Result.failure(IllegalStateException("Not signed in."))
        user.reload().await()
        val refreshed = Firebase.auth.currentUser ?: return Result.failure(IllegalStateException("Not signed in."))
        runCatching { refreshed.getIdToken(true).await() }
        val email = refreshed.email?.trim().orEmpty()
        if (email.isBlank()) {
            return Result.failure(IllegalStateException("No email address attached to your current login."))
        }
        if (refreshed.isEmailVerified) {
            return Result.success(EmailVerificationDispatchResult(email = email, alreadyVerified = true))
        }
        refreshed.sendEmailVerification().await()
        Result.success(EmailVerificationDispatchResult(email = email, alreadyVerified = false))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        if (isTokenInvalidatedAuthException(e)) {
            Result.failure(SessionExpiredAfterSecurityChangeException(mapFirebaseAuthException(e)))
        } else {
            Result.failure(IllegalStateException(mapFirebaseAuthException(e, "Failed to send verification email."), e))
        }
    }
}

suspend fun refreshCurrentFirebaseUser(): Result<AdminAuthSecurityState> {
    return try {
        val user = Firebase.auth.currentUser ?: return Result.failure(IllegalStateException("Not signed in."))
        user.reload().await()
        val refreshed = Firebase.auth.currentUser
            ?: return Result.failure(IllegalStateException("Not signed in."))
        // Force-refresh JWT ID token so Firestore Security Rules see updated token.email & token.email_verified claims immediately
        refreshed.getIdToken(true).await()
        Result.success(readCurrentAdminSecurityState(refreshed))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        if (isTokenInvalidatedAuthException(e)) {
            Result.failure(
                SessionExpiredAfterSecurityChangeException(
                    "Your email verification completed on Firebase and invalidated the old session token. Sign out and sign back in with your new email address to finish syncing."
                )
            )
        } else {
            Result.failure(IllegalStateException(mapFirebaseAuthException(e, "Failed to refresh auth session."), e))
        }
    }
}

suspend fun reauthenticateCurrentUserWithPassword(currentPassword: String): Result<Unit> {
    return try {
        val user = Firebase.auth.currentUser ?: return Result.failure(IllegalStateException("Not signed in."))
        val email = user.email?.takeIf { it.isNotBlank() }
            ?: return Result.failure(IllegalStateException("Account has no email attached."))
        val credential = EmailAuthProvider.getCredential(email, currentPassword)
        user.reauthenticate(credential).await()
        runCatching { user.getIdToken(true).await() }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(
            IllegalStateException(
                mapFirebaseAuthException(
                    error = e,
                    fallback = "Password re-authentication failed.",
                    duringCurrentPasswordCheck = true
                ),
                e
            )
        )
    }
}

suspend fun reauthenticateCurrentUserWithGoogle(
    context: Context,
    credentialManager: CredentialManager
): Result<Unit> {
    return try {
        val user = Firebase.auth.currentUser ?: return Result.failure(IllegalStateException("Not signed in."))
        val clientId = resolveDefaultWebClientId(context)
            ?: return Result.failure(IllegalStateException("Google Sign-In client ID missing."))
        val activityContext = context.findActivity()
            ?: return Result.failure(IllegalStateException("Unable to locate active screen for Google re-verification."))
        val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
        val primaryRequest = GetCredentialRequest.Builder()
            .addCredentialOption(signInOption)
            .build()
        val response = try {
            credentialManager.getCredential(activityContext, primaryRequest)
        } catch (_: NoCredentialException) {
            val fallbackOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(false)
                .setServerClientId(clientId)
                .build()
            credentialManager.getCredential(
                activityContext,
                GetCredentialRequest.Builder().addCredentialOption(fallbackOption).build()
            )
        }
        val cred = response.credential
        if (cred !is CustomCredential || cred.type != TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
            return Result.failure(IllegalStateException("Unexpected credential returned from Google."))
        }
        val googleCred = GoogleIdTokenCredential.createFrom(cred.data)
        user.reauthenticate(GoogleAuthProvider.getCredential(googleCred.idToken, null)).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: GetCredentialCancellationException) {
        Result.failure(IllegalStateException("Google re-verification was cancelled."))
    } catch (e: Exception) {
        Result.failure(IllegalStateException(mapFirebaseAuthException(e, "Google re-verification failed."), e))
    }
}

suspend fun updateAuthDisplayName(displayName: String): Result<Unit> {
    return try {
        val user = Firebase.auth.currentUser ?: return Result.failure(IllegalStateException("Not signed in."))
        val request = userProfileChangeRequest {
            this.displayName = displayName.trim().take(100)
        }
        user.updateProfile(request).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(IllegalStateException(mapFirebaseAuthException(e, "Could not update display name."), e))
    }
}

suspend fun linkPasswordToCurrentAccount(
    newPassword: String,
    emailOverride: String? = null
): Result<AdminAuthSecurityState> {
    return try {
        val user = Firebase.auth.currentUser ?: return Result.failure(IllegalStateException("Not signed in."))
        val email = (emailOverride ?: user.email)?.trim()?.takeIf { isValidEmailAddress(it) }
            ?: return Result.failure(IllegalStateException("Valid account email is required to link password."))
        require(newPassword.length >= 8) { "Password must be at least 8 characters." }
        val cred = EmailAuthProvider.getCredential(email, newPassword)
        user.linkWithCredential(cred).await()
        user.reload().await()
        val refreshed = Firebase.auth.currentUser ?: user
        runCatching { refreshed.getIdToken(true).await() }
        Result.success(readCurrentAdminSecurityState(refreshed))
    } catch (e: CancellationException) {
        throw e
    } catch (e: FirebaseAuthRecentLoginRequiredException) {
        Result.failure(RecentLoginRequiredException(mapFirebaseAuthException(e)))
    } catch (e: Exception) {
        Result.failure(IllegalStateException(mapFirebaseAuthException(e, "Failed to link Email/Password login."), e))
    }
}

suspend fun changeCurrentAccountPassword(
    currentPassword: String?,
    newPassword: String
): Result<AdminAuthSecurityState> {
    return try {
        val user = Firebase.auth.currentUser ?: return Result.failure(IllegalStateException("Not signed in."))
        require(newPassword.length >= 8) { "New password must be at least 8 characters." }
        val isPasswordLinked = user.providerData.any { it.providerId == EmailAuthProvider.PROVIDER_ID }
        if (isPasswordLinked && !currentPassword.isNullOrBlank()) {
            require(currentPassword != newPassword) { "New password must be different from your current password." }
            val email = user.email ?: return Result.failure(IllegalStateException("Missing account email."))
            try {
                user.reauthenticate(EmailAuthProvider.getCredential(email, currentPassword)).await()
            } catch (reauthErr: CancellationException) {
                throw reauthErr
            } catch (reauthErr: Exception) {
                return Result.failure(
                    IllegalStateException(
                        mapFirebaseAuthException(
                            error = reauthErr,
                            fallback = "Current password verification failed.",
                            duringCurrentPasswordCheck = true
                        ),
                        reauthErr
                    )
                )
            }
        }
        user.updatePassword(newPassword).await()
        user.reload().await()
        val refreshed = Firebase.auth.currentUser ?: user
        runCatching { refreshed.getIdToken(true).await() }
        Result.success(readCurrentAdminSecurityState(refreshed))
    } catch (e: CancellationException) {
        throw e
    } catch (e: FirebaseAuthRecentLoginRequiredException) {
        Result.failure(RecentLoginRequiredException(mapFirebaseAuthException(e)))
    } catch (e: Exception) {
        Result.failure(IllegalStateException(mapFirebaseAuthException(e, "Failed to update password."), e))
    }
}

suspend fun requestVerifiedEmailChange(
    newEmail: String,
    currentPassword: String? = null
): Result<String> {
    return try {
        val user = Firebase.auth.currentUser ?: return Result.failure(IllegalStateException("Not signed in."))
        val cleanNewEmail = newEmail.trim().lowercase()
        require(isValidEmailAddress(cleanNewEmail)) { "Enter a valid new email address." }
        require(!cleanNewEmail.equals(user.email, ignoreCase = true)) { "New email must differ from your current email." }
        val isPasswordLinked = user.providerData.any { it.providerId == EmailAuthProvider.PROVIDER_ID }
        if (isPasswordLinked && !currentPassword.isNullOrBlank()) {
            val existingEmail = user.email ?: return Result.failure(IllegalStateException("Missing current email."))
            try {
                user.reauthenticate(EmailAuthProvider.getCredential(existingEmail, currentPassword)).await()
            } catch (reauthErr: CancellationException) {
                throw reauthErr
            } catch (reauthErr: Exception) {
                return Result.failure(
                    IllegalStateException(
                        mapFirebaseAuthException(
                            error = reauthErr,
                            fallback = "Current password verification failed.",
                            duringCurrentPasswordCheck = true
                        ),
                        reauthErr
                    )
                )
            }
        }
        user.verifyBeforeUpdateEmail(cleanNewEmail).await()
        Result.success(
            "Verification link sent to $cleanNewEmail. Open the link in that email (check Spam/Promotions too), then tap 'Verify & Sync Now'."
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: FirebaseAuthRecentLoginRequiredException) {
        Result.failure(RecentLoginRequiredException(mapFirebaseAuthException(e)))
    } catch (e: Exception) {
        if (isTokenInvalidatedAuthException(e)) {
            Result.failure(SessionExpiredAfterSecurityChangeException(mapFirebaseAuthException(e)))
        } else {
            Result.failure(IllegalStateException(mapFirebaseAuthException(e, "Failed to request email change."), e))
        }
    }
}

/**
 * Provisions a new Firebase Authentication user (Email/Password) using an isolated secondary
 * FirebaseApp instance so the currently signed-in Super Admin is NEVER logged out.
 */
suspend fun provisionUserLoginViaSecondaryApp(
    context: Context,
    email: String,
    temporaryPassword: String,
    displayName: String
): Result<String> {
    val cleanEmail = email.trim().lowercase()
    val cleanName = displayName.trim().take(100)
    if (!cleanEmail.contains("@")) {
        return Result.failure(IllegalArgumentException("Valid email address is required."))
    }
    if (temporaryPassword.length < 8) {
        return Result.failure(IllegalArgumentException("Temporary password must be at least 8 characters."))
    }
    val secondaryName = "admin_user_provisioner"
    val secondaryApp = try {
        FirebaseApp.getInstance(secondaryName)
    } catch (_: IllegalStateException) {
        FirebaseApp.initializeApp(context.applicationContext, FirebaseApp.getInstance().options, secondaryName)
    }
    val secondaryAuth = FirebaseAuth.getInstance(secondaryApp)
    return try {
        val result = withContext(NonCancellable) {
            secondaryAuth.createUserWithEmailAndPassword(cleanEmail, temporaryPassword).await()
        }
        val createdUser = result.user
            ?: return Result.failure(IllegalStateException("Firebase Auth did not return a user ID."))
        if (cleanName.isNotBlank()) {
            runCatching {
                createdUser.updateProfile(userProfileChangeRequest { this.displayName = cleanName }).await()
            }
        }
        val newUid = createdUser.uid
        withContext(NonCancellable) {
            secondaryAuth.signOut()
        }
        Result.success(newUid)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        withContext(NonCancellable) {
            runCatching { secondaryAuth.signOut() }
        }
        Result.failure(IllegalStateException(mapFirebaseAuthException(e, "Could not provision Firebase login."), e))
    }
}

// ==================== IN-APP EMAIL ACTION LINK VERIFICATION (PASSWORD RESET / VERIFY / CHANGE) ====================

data class EmailActionCodeInspection(
    val mode: EmailActionMode,
    val email: String? = null,
    val previousEmail: String? = null
)

suspend fun inspectEmailActionCode(oobCode: String): Result<EmailActionCodeInspection> {
    return try {
        val cleanCode = oobCode.trim()
        require(cleanCode.length >= 8) { "Invalid verification code." }
        val result = Firebase.auth.checkActionCode(cleanCode).await()
        val mode = when (result.operation) {
            ActionCodeResult.PASSWORD_RESET -> EmailActionMode.RESET_PASSWORD
            ActionCodeResult.VERIFY_EMAIL -> EmailActionMode.VERIFY_EMAIL
            ActionCodeResult.VERIFY_BEFORE_CHANGE_EMAIL -> EmailActionMode.VERIFY_AND_CHANGE_EMAIL
            ActionCodeResult.RECOVER_EMAIL -> EmailActionMode.RECOVER_EMAIL
            ActionCodeResult.SIGN_IN_WITH_EMAIL_LINK -> EmailActionMode.SIGN_IN
            else -> EmailActionMode.UNKNOWN
        }
        val info = result.info
        val prevEmail = (info as? ActionCodeEmailInfo)?.previousEmail?.takeIf { it.isNotBlank() }
        Result.success(
            EmailActionCodeInspection(
                mode = mode,
                email = info?.email?.takeIf { it.isNotBlank() },
                previousEmail = prevEmail
            )
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(IllegalStateException(friendlyActionCodeFailureMessage(e), e))
    }
}

suspend fun verifyResetPasswordCode(oobCode: String): Result<String> {
    return try {
        val cleanCode = oobCode.trim()
        require(cleanCode.length >= 8) { "Invalid password reset code." }
        val accountEmail = Firebase.auth.verifyPasswordResetCode(cleanCode).await()
        Result.success(accountEmail)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(
            IllegalStateException(friendlyActionCodeFailureMessage(e, EmailActionMode.RESET_PASSWORD), e)
        )
    }
}

suspend fun confirmResetPasswordWithCode(
    oobCode: String,
    newPassword: String
): Result<Unit> {
    return try {
        val cleanCode = oobCode.trim()
        require(cleanCode.length >= 8) { "Invalid password reset code." }
        require(newPassword.length >= 8) { "Password must be at least 8 characters." }
        Firebase.auth.confirmPasswordReset(cleanCode, newPassword).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(
            IllegalStateException(
                if (isActionCodeExpiredOrUsedThrowable(e)) {
                    friendlyActionCodeFailureMessage(e, EmailActionMode.RESET_PASSWORD)
                } else {
                    mapFirebaseAuthException(e, "Failed to update password.")
                },
                e
            )
        )
    }
}

suspend fun applyEmailActionCode(
    oobCode: String,
    knownMode: EmailActionMode = EmailActionMode.UNKNOWN
): Result<EmailActionMode> {
    return try {
        val cleanCode = oobCode.trim()
        require(cleanCode.length >= 8) { "Invalid verification code." }
        Firebase.auth.applyActionCode(cleanCode).await()
        // If user is currently signed in, reload + refresh JWT so UI & Firestore rules reflect verified status immediately
        val current = Firebase.auth.currentUser
        if (current != null) {
            runCatching {
                current.reload().await()
                Firebase.auth.currentUser?.getIdToken(true)?.await()
            }
        }
        Result.success(knownMode)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(
            IllegalStateException(friendlyActionCodeFailureMessage(e, knownMode), e)
        )
    }
}


