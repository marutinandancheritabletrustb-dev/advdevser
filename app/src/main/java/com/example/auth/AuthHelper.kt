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
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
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
    onSignOutComplete: () -> Unit = {}
) {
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

fun mapFirebaseAuthException(error: Throwable, fallback: String = "Authentication operation failed."): String {
    if (error is RecentLoginRequiredException || error is FirebaseAuthRecentLoginRequiredException) {
        return "For your security, please re-authenticate before changing email or password."
    }
    val authEx = error as? FirebaseAuthException
    val code = authEx?.errorCode.orEmpty()
    val raw = error.localizedMessage ?: error.message ?: fallback
    return when {
        code.equals("ERROR_OPERATION_NOT_ALLOWED", ignoreCase = true) ||
            raw.contains("OPERATION_NOT_ALLOWED", ignoreCase = true) ->
            "Email/Password provider is not enabled yet in Firebase Console → Authentication → Sign-in method. Enable it there or use Google Sign-In."
        code.equals("ERROR_WRONG_PASSWORD", ignoreCase = true) ||
            code.equals("ERROR_INVALID_CREDENTIAL", ignoreCase = true) ->
            "Incorrect email or password. Please verify your credentials or tap Forgot Password."
        code.equals("ERROR_USER_NOT_FOUND", ignoreCase = true) ->
            "No password login exists for this email yet. Try Sign in with Google or ask an Admin to provision your account."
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
        require(cleanEmail.contains("@")) { "Enter a valid email address." }
        require(password.length >= 6) { "Enter your password (at least 6 characters)." }
        val result = withContext(NonCancellable) {
            Firebase.auth.signInWithEmailAndPassword(cleanEmail, password).await()
        }
        val user = result.user ?: Firebase.auth.currentUser
            ?: return Result.failure(IllegalStateException("Signed in user missing."))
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
        require(cleanEmail.contains("@")) { "Enter a valid email address." }
        Firebase.auth.sendPasswordResetEmail(cleanEmail).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(IllegalStateException(mapFirebaseAuthException(e, "Failed to send password reset email."), e))
    }
}

suspend fun refreshCurrentFirebaseUser(): Result<AdminAuthSecurityState> {
    return try {
        val user = Firebase.auth.currentUser ?: return Result.failure(IllegalStateException("Not signed in."))
        user.reload().await()
        Result.success(readCurrentAdminSecurityState(Firebase.auth.currentUser))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(IllegalStateException(mapFirebaseAuthException(e, "Failed to refresh auth session."), e))
    }
}

suspend fun reauthenticateCurrentUserWithPassword(currentPassword: String): Result<Unit> {
    return try {
        val user = Firebase.auth.currentUser ?: return Result.failure(IllegalStateException("Not signed in."))
        val email = user.email?.takeIf { it.isNotBlank() }
            ?: return Result.failure(IllegalStateException("Account has no email attached."))
        val credential = EmailAuthProvider.getCredential(email, currentPassword)
        user.reauthenticate(credential).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(IllegalStateException(mapFirebaseAuthException(e, "Password re-authentication failed."), e))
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
        val email = (emailOverride ?: user.email)?.trim()?.takeIf { it.contains("@") }
            ?: return Result.failure(IllegalStateException("Valid account email is required to link password."))
        require(newPassword.length >= 8) { "Password must be at least 8 characters." }
        val cred = EmailAuthProvider.getCredential(email, newPassword)
        user.linkWithCredential(cred).await()
        user.reload().await()
        Result.success(readCurrentAdminSecurityState(Firebase.auth.currentUser))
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
            val email = user.email ?: return Result.failure(IllegalStateException("Missing account email."))
            user.reauthenticate(EmailAuthProvider.getCredential(email, currentPassword)).await()
        }
        user.updatePassword(newPassword).await()
        user.reload().await()
        Result.success(readCurrentAdminSecurityState(Firebase.auth.currentUser))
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
        require(cleanNewEmail.contains("@") && cleanNewEmail.contains(".")) { "Enter a valid new email address." }
        require(!cleanNewEmail.equals(user.email, ignoreCase = true)) { "New email must differ from your current email." }
        val isPasswordLinked = user.providerData.any { it.providerId == EmailAuthProvider.PROVIDER_ID }
        if (isPasswordLinked && !currentPassword.isNullOrBlank()) {
            val existingEmail = user.email ?: return Result.failure(IllegalStateException("Missing current email."))
            user.reauthenticate(EmailAuthProvider.getCredential(existingEmail, currentPassword)).await()
        }
        user.verifyBeforeUpdateEmail(cleanNewEmail).await()
        Result.success("Verification email sent to $cleanNewEmail. Click the verification link in that inbox, then tap 'Refresh & Sync Email'.")
    } catch (e: CancellationException) {
        throw e
    } catch (e: FirebaseAuthRecentLoginRequiredException) {
        Result.failure(RecentLoginRequiredException(mapFirebaseAuthException(e)))
    } catch (e: Exception) {
        Result.failure(IllegalStateException(mapFirebaseAuthException(e, "Failed to request email change."), e))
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

