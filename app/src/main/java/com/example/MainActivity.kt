package com.example

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.SyncProblem
import androidx.compose.material.icons.filled.WorkHistory
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.EmailActionMode
import com.example.auth.attemptAutoSignIn
import com.example.auth.authStateFlow
import com.example.auth.parseFirebaseEmailActionLink
import com.example.auth.signOut
import com.example.core.AppNotificationHelper
import com.example.core.AppPreferences
import com.example.core.LocalAppStrings
import com.example.core.PreferencesManager
import com.example.core.SecurityEngine
import com.example.core.stringsForLanguage
import com.example.data.AdvocateProfile
import com.example.data.AdvocateReview
import com.example.data.AppNotification
import com.example.data.BackupScheduleConfig
import com.example.data.DisputeEntry
import com.example.data.HireAdvocateRepository
import com.example.data.LegalEnquiry
import com.example.data.NotificationCategory
import com.example.data.PaymentGatewayProvider
import com.example.data.PlatformComplianceConfig
import com.example.data.UserProfile
import com.example.data.UserRole
import com.example.ui.components.BrandCrestBadge
import com.example.ui.components.LocationPickerDialog
import com.example.ui.components.PremiumPrimaryButton
import com.example.ui.components.PremiumSubScreenTopBar
import com.example.ui.components.PremiumSurfaceCard
import com.example.ui.theme.appColors
import com.example.ui.screens.AdminSection
import com.example.ui.screens.AdvocateDashboardScreen
import com.example.ui.screens.AdvocateDetailScreen
import com.example.ui.screens.AdvocateProfileFormScreen
import com.example.ui.screens.AdvocateRegistrationScreen
import com.example.ui.screens.AgentDashboardScreen
import com.example.ui.screens.AgentRegistrationScreen
import com.example.ui.screens.AppLockOverlayScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CaseMarketHubScreen
import com.example.ui.screens.ClientHomeScreen
import com.example.ui.screens.ClientRegistrationScreen
import com.example.ui.screens.ClientWorkHubScreen
import com.example.ui.screens.DiscoverAdvocatesScreen
import com.example.ui.screens.DisputeCenterScreen
import com.example.ui.screens.EmailActionLinkDialog
import com.example.ui.screens.EnquiryChatScreen
import com.example.ui.screens.EscrowPaymentHubScreen
import com.example.ui.screens.GrievanceRedressalScreen
import com.example.ui.screens.LanguageSelectionScreen
import com.example.ui.screens.LegalComplianceCenterScreen
import com.example.ui.screens.MatterWorkspaceScreen
import com.example.ui.screens.MessagesListScreen
import com.example.ui.screens.NotificationsCenterScreen
import com.example.ui.screens.PendingManualRegistration
import com.example.ui.screens.PinAuthModal
import com.example.ui.screens.PinDialogPurpose
import com.example.ui.screens.ProfileAndSettingsScreen
import com.example.ui.screens.RoleSelectionScreen
import com.example.ui.screens.SecurityCenterScreen
import com.example.ui.screens.SplashLoadingScreen
import com.example.ui.screens.SubmitLegalEnquiryScreen
import com.example.ui.screens.SuperAdminConsoleScreen
import com.example.ui.screens.UserManualAndFlowScreen
import com.example.ui.theme.ErrorCrimson
import com.example.ui.theme.EscrowEmerald
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.HireAdvocateTheme
import com.example.ui.theme.NavyPrimary
import com.example.viewmodel.HireAdvocateViewModel
import com.example.viewmodel.UiState
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import com.razorpay.PaymentData
import com.razorpay.PaymentResultWithDataListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity(), PaymentResultWithDataListener {
    private val pendingEmailActionLinkFlow = MutableStateFlow<String?>(null)
    var razorpayResultCallback: ((paymentId: String?, data: PaymentData?) -> Unit)? = null
    var razorpayErrorCallback: ((code: Int, description: String?) -> Unit)? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        captureEmailActionIntent(intent)
        setContent {
            val pendingLink by pendingEmailActionLinkFlow.collectAsStateWithLifecycle()
            HireAdvocateRootApp(
                incomingEmailActionLink = pendingLink,
                onConsumeIncomingEmailActionLink = { pendingEmailActionLinkFlow.value = null }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        captureEmailActionIntent(intent)
    }

    override fun onPaymentSuccess(razorpayPaymentId: String?, paymentData: PaymentData?) {
        razorpayResultCallback?.invoke(razorpayPaymentId, paymentData)
    }

    override fun onPaymentError(code: Int, description: String?, paymentData: PaymentData?) {
        razorpayErrorCallback?.invoke(code, description)
    }

    private fun captureEmailActionIntent(intent: Intent?) {
        val rawUrl = intent?.dataString?.takeIf { it.isNotBlank() } ?: return
        if (parseFirebaseEmailActionLink(rawUrl) != null) {
            pendingEmailActionLinkFlow.value = rawUrl
        }
    }
}

private enum class MainTab(val icon: ImageVector) {
    HOME(Icons.Filled.Home),
    DISCOVER(Icons.Filled.Search),
    MARKET(Icons.Filled.Storefront),
    WORK(Icons.Filled.WorkHistory),
    MESSAGES(Icons.Filled.Forum),
    PROFILE(Icons.Filled.Person)
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private sealed interface ActiveSubScreen {
    data object None : ActiveSubScreen
    data class AdvocateDetail(val advocate: AdvocateProfile) : ActiveSubScreen
    data class SubmitEnquiry(val advocate: AdvocateProfile) : ActiveSubScreen
    data class Chat(val enquiry: LegalEnquiry) : ActiveSubScreen
    data object MessagesList : ActiveSubScreen
    data class MatterWorkspace(val enquiryId: String) : ActiveSubScreen
    data object Payments : ActiveSubScreen
    data class DisputeCenter(
        val initialDisputeId: String? = null,
        val initialPaymentId: String? = null
    ) : ActiveSubScreen
    data object SecurityCenter : ActiveSubScreen
    data object EditAdvocateProfile : ActiveSubScreen
    data class LegalCenter(val initialDocId: String? = null) : ActiveSubScreen
    data object GrievanceCenter : ActiveSubScreen
    data object Notifications : ActiveSubScreen
    data object UserManual : ActiveSubScreen
    data class CaseDiary(val initialBucket: com.example.core.DiaryFilterBucket = com.example.core.DiaryFilterBucket.TODAY) : ActiveSubScreen
    data class CaseDiaryDetail(val entryId: String) : ActiveSubScreen
}

private data class PendingPaymentPinAction(
    val title: String,
    val subtitle: String,
    val onAuthorized: () -> Unit
)

@Composable
fun HireAdvocateRootApp(
    incomingEmailActionLink: String? = null,
    onConsumeIncomingEmailActionLink: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val preferencesManager = remember(context) { PreferencesManager(context.applicationContext) }
    val preferences by preferencesManager.preferencesFlow.collectAsStateWithLifecycle(initialValue = AppPreferences())
    val credentialManager = remember(context) { CredentialManager.create(context) }

    // Apply Android FLAG_SECURE dynamically to shield legal documents & payment PINs from screenshots/recents
    LaunchedEffect(preferences.screenshotProtectionEnabled) {
        SecurityEngine.applyScreenshotProtection(
            activity = context.findActivity(),
            enabled = preferences.screenshotProtectionEnabled
        )
    }

    val firebaseReady = remember(context) {
        try {
            FirebaseApp.getApps(context).isNotEmpty() || FirebaseApp.initializeApp(context) != null
        } catch (_: Exception) {
            false
        }
    }

    val appStrings = remember(preferences.languageCode) {
        stringsForLanguage(preferences.languageCode)
    }

    HireAdvocateTheme(
        darkTheme = preferences.darkThemeEnabled,
        languageCode = preferences.languageCode
    ) {
        CompositionLocalProvider(LocalAppStrings provides appStrings) {
            if (!firebaseReady) {
                Scaffold(contentWindowInsets = WindowInsets.safeDrawing) { innerPadding ->
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .padding(24.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        BrandCrestBadge(sizeDp = 72)
                        Spacer(modifier = Modifier.height(18.dp))
                        Text(
                            text = "Firebase Setup Required in APK",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "This APK was built without app/google-services.json (for example, from GitHub Actions without the GOOGLE_SERVICES_JSON secret).\n\nTo fix: in your GitHub repository open Settings -> Secrets and variables -> Actions -> New repository secret named GOOGLE_SERVICES_JSON with the contents of app/google-services.json, then re-run Build Debug APK.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
                return@CompositionLocalProvider
            }

            val currentUser by remember {
                try {
                    Firebase.auth.authStateFlow()
                } catch (_: Exception) {
                    flowOf(null)
                }
            }.collectAsStateWithLifecycle(
                initialValue = try {
                    Firebase.auth.currentUser
                } catch (_: Exception) {
                    null
                }
            )

            var manualSignedInUser by remember { mutableStateOf<FirebaseUser?>(null) }
            var preAuthRegistrationRole by remember { mutableStateOf<UserRole?>(null) }
            var pendingManualRegistration by remember { mutableStateOf<PendingManualRegistration?>(null) }
            var showPreAuthLegalCenter by remember { mutableStateOf(false) }
            var preAuthLegalDocId by remember { mutableStateOf<String?>(null) }
            var showPreAuthUserManual by remember { mutableStateOf(false) }
            var securityRefreshSignal by remember { mutableIntStateOf(0) }

            LaunchedEffect(currentUser) {
                if (currentUser != null) {
                    manualSignedInUser = null
                }
            }

            val activeUser = currentUser ?: manualSignedInUser

            var autoSignInChecked by remember {
                mutableStateOf(
                    try {
                        Firebase.auth.currentUser != null
                    } catch (_: Exception) {
                        true
                    }
                )
            }

            LaunchedEffect(Unit) {
                val signedIn = try {
                    Firebase.auth.currentUser
                } catch (_: Exception) {
                    null
                }
                if (signedIn == null) {
                    attemptAutoSignIn(
                        context = context,
                        credentialManager = credentialManager,
                        onAuthSuccess = { user ->
                            manualSignedInUser = user
                            autoSignInChecked = true
                        },
                        onUnauthenticated = { autoSignInChecked = true },
                        scope = scope
                    )
                } else {
                    manualSignedInUser = signedIn
                    autoSignInChecked = true
                }
            }

            when {
                !autoSignInChecked -> SplashLoadingScreen()

                activeUser == null && !preferences.languageChosen -> {
                    LanguageSelectionScreen(
                        selectedCode = preferences.languageCode,
                        onSelectLanguage = { code ->
                            scope.launch { preferencesManager.setLanguage(code) }
                        }
                    )
                }

                activeUser == null && preAuthRegistrationRole != null -> {
                    when (preAuthRegistrationRole!!) {
                        UserRole.CLIENT -> ClientRegistrationScreen(
                            isAuthenticated = false,
                            defaultName = "",
                            authenticatedEmail = null,
                            selectedLanguage = preferences.languageCode,
                            onBack = { preAuthRegistrationRole = null },
                            onAuthenticatedSubmit = {},
                            onGoogleAuthAndRegister = { user, reg ->
                                pendingManualRegistration = reg
                                preAuthRegistrationRole = null
                                manualSignedInUser = user
                                autoSignInChecked = true
                            }
                        )

                        UserRole.ADVOCATE -> AdvocateRegistrationScreen(
                            isAuthenticated = false,
                            defaultName = "",
                            authenticatedEmail = null,
                            selectedLanguage = preferences.languageCode,
                            onBack = { preAuthRegistrationRole = null },
                            onAuthenticatedSubmit = {},
                            onGoogleAuthAndRegister = { user, reg ->
                                pendingManualRegistration = reg
                                preAuthRegistrationRole = null
                                manualSignedInUser = user
                                autoSignInChecked = true
                            }
                        )

                        UserRole.AGENT -> AgentRegistrationScreen(
                            isAuthenticated = false,
                            defaultName = "",
                            authenticatedEmail = null,
                            selectedLanguage = preferences.languageCode,
                            onBack = { preAuthRegistrationRole = null },
                            onAuthenticatedSubmit = {},
                            onGoogleAuthAndRegister = { user, reg ->
                                pendingManualRegistration = reg
                                preAuthRegistrationRole = null
                                manualSignedInUser = user
                                autoSignInChecked = true
                            }
                        )
                    }
                }

                activeUser == null && showPreAuthLegalCenter -> {
                    LegalComplianceCenterScreen(
                        isAuthenticated = false,
                        initialDocumentId = preAuthLegalDocId,
                        onShowMessage = { msg ->
                            android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_SHORT).show()
                        },
                        onBack = {
                            showPreAuthLegalCenter = false
                            preAuthLegalDocId = null
                        }
                    )
                }

                activeUser == null && showPreAuthUserManual -> {
                    UserManualAndFlowScreen(
                        initialLanguage = preferences.languageCode,
                        onBack = { showPreAuthUserManual = false }
                    )
                }

                activeUser == null -> {
                    AuthScreen(
                        selectedLanguage = preferences.languageCode,
                        onChangeLanguage = { code ->
                            scope.launch { preferencesManager.setLanguage(code) }
                        },
                        onOpenManualRegister = { role ->
                            preAuthRegistrationRole = role
                        },
                        onOpenLegalCenter = { docId ->
                            preAuthLegalDocId = docId
                            showPreAuthLegalCenter = true
                        },
                        onOpenUserManual = { showPreAuthUserManual = true },
                        onAuthSuccess = { user ->
                            manualSignedInUser = user
                            autoSignInChecked = true
                        }
                    )
                }

                else -> {
                    // Key authenticated scope by UID so ViewModel & Firestore listeners cleanly reset across accounts
                    key(activeUser.uid) {
                        AuthenticatedHireAdvocateShell(
                            user = activeUser,
                            preferencesManager = preferencesManager,
                            credentialManager = credentialManager,
                            pendingRegistration = pendingManualRegistration,
                            securityRefreshSignal = securityRefreshSignal,
                            onPendingRegistrationConsumed = { pendingManualRegistration = null },
                            onSignedOut = {
                                manualSignedInUser = null
                                pendingManualRegistration = null
                                preAuthRegistrationRole = null
                            }
                        )
                    }
                }
            }

            if (!incomingEmailActionLink.isNullOrBlank()) {
                EmailActionLinkDialog(
                    initialRawLink = incomingEmailActionLink,
                    suggestedEmail = activeUser?.email.orEmpty(),
                    preferredResendMode = if (activeUser != null) EmailActionMode.VERIFY_EMAIL else EmailActionMode.RESET_PASSWORD,
                    isUserSignedIn = activeUser != null,
                    onDismiss = onConsumeIncomingEmailActionLink,
                    onActionCompleted = { _, _ ->
                        if (activeUser != null) {
                            securityRefreshSignal += 1
                        }
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedHireAdvocateShell(
    user: FirebaseUser,
    preferencesManager: PreferencesManager,
    credentialManager: CredentialManager,
    pendingRegistration: PendingManualRegistration?,
    securityRefreshSignal: Int = 0,
    onPendingRegistrationConsumed: () -> Unit,
    onSignedOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val strings = LocalAppStrings.current

    // Resolve named Firestore database from generated firebase_applet_config.xml at factory boundary
    val factory = remember(user.uid) {
        viewModelFactory {
            initializer {
                val dbId = context.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(dbId)
                val repo = HireAdvocateRepository(db, Firebase.auth, preferencesManager)
                HireAdvocateViewModel(
                    repository = repo,
                    preferencesManager = preferencesManager,
                    currentUserId = user.uid,
                    currentUserEmail = user.email.orEmpty(),
                    currentUserDisplayName = user.displayName ?: user.email?.substringBefore("@") ?: "User"
                )
            }
        }
    }
    val vm: HireAdvocateViewModel = viewModel(key = user.uid, factory = factory)

    val preferences by vm.preferences.collectAsStateWithLifecycle()
    val isAdmin by vm.isAdmin.collectAsStateWithLifecycle()
    val adminModeActive by vm.adminModeActive.collectAsStateWithLifecycle()
    val snackbarMsg by vm.snackbarMessage.collectAsStateWithLifecycle()
    val userProfileState by vm.userProfileState.collectAsStateWithLifecycle()
    val complianceConfig by vm.complianceConfig.collectAsStateWithLifecycle()
    val razorpayBusy by vm.razorpayBusy.collectAsStateWithLifecycle()
    val hostActivity = context.findActivity() as? MainActivity
    androidx.compose.runtime.DisposableEffect(hostActivity, vm) {
        hostActivity?.razorpayResultCallback = { paymentId, data ->
            vm.handleRazorpayPaymentSuccess(paymentId, data)
        }
        hostActivity?.razorpayErrorCallback = { code, desc ->
            vm.handleRazorpayPaymentError(code, desc)
        }
        onDispose {
            hostActivity?.razorpayResultCallback = null
            hostActivity?.razorpayErrorCallback = null
        }
    }
    val activeLocation by vm.activeLocation.collectAsStateWithLifecycle()
    val searchFilters by vm.searchFilters.collectAsStateWithLifecycle()
    val nearbyAdvocatesState by vm.filteredNearbyAdvocates.collectAsStateWithLifecycle()
    val myAdvocateState by vm.myAdvocateProfileState.collectAsStateWithLifecycle()
    val myVerificationDocs by vm.myVerificationDocs.collectAsStateWithLifecycle()
    val myEnquiriesState by vm.myEnquiriesState.collectAsStateWithLifecycle()
    val caseDiaryState by vm.caseDiaryState.collectAsStateWithLifecycle()
    val diaryCounts by vm.diaryCounts.collectAsStateWithLifecycle()
    val myPaymentsState by vm.myPaymentsState.collectAsStateWithLifecycle()
    val myPayoutMethodsState by vm.myPayoutMethodsState.collectAsStateWithLifecycle()
    val myWithdrawalsState by vm.myWithdrawalsState.collectAsStateWithLifecycle()
    val myDisputesState by vm.myDisputesState.collectAsStateWithLifecycle()
    val selectedDisputeEntriesState by vm.selectedDisputeEntriesState.collectAsStateWithLifecycle()
    val advocateWalletSummary by vm.advocateWalletSummary.collectAsStateWithLifecycle()
    val clientRefundWalletSummary by vm.clientRefundWalletSummary.collectAsStateWithLifecycle()
    val activeChatMessages by vm.activeChatMessages.collectAsStateWithLifecycle()
    val workspaceMilestonesState by vm.workspaceMilestonesState.collectAsStateWithLifecycle()
    val workspaceDocumentsState by vm.workspaceDocumentsState.collectAsStateWithLifecycle()
    val allReviewsState by vm.allReviewsState.collectAsStateWithLifecycle()
    val myConsentsState by vm.myConsentsState.collectAsStateWithLifecycle()
    val myComplaintsState by vm.myComplaintsState.collectAsStateWithLifecycle()
    val myNotificationsState by vm.myNotificationsState.collectAsStateWithLifecycle()

    val allReviews = (allReviewsState as? UiState.Success)?.data.orEmpty()
    val reviewsByAdvocate = remember(allReviews) { allReviews.groupBy { it.advocateId } }
    val publicReviewsByAdvocate = remember(reviewsByAdvocate, complianceConfig.publicRatingsEnabled) {
        if (complianceConfig.publicRatingsEnabled) reviewsByAdvocate else emptyMap()
    }
    val reviewsByEnquiry = remember(allReviews) { allReviews.associateBy { it.enquiryId } }
    val favoriteAdvocateIds = remember(userProfileState) {
        (userProfileState as? UiState.Success)?.data?.favoriteAdvocateIds?.toSet() ?: emptySet()
    }

    // Admin-only streams needed at shell scope (rest are collected inside SuperAdminConsoleHost to keep bytecode compact)
    val adminNotificationsState by vm.adminNotificationsState.collectAsStateWithLifecycle()
    val backupSchedule by vm.backupScheduleState.collectAsStateWithLifecycle()
    val selectedRequirementId by vm.selectedRequirementId.collectAsStateWithLifecycle()
    val advocateMarketSubTabHint by vm.advocateMarketSubTabHint.collectAsStateWithLifecycle()
    val openCaseRequirementsState by vm.openCaseRequirementsState.collectAsStateWithLifecycle()
    val hasMoreOpenRequirements by vm.hasMoreOpenRequirements.collectAsStateWithLifecycle()
    val isLoadingMoreOpenRequirements by vm.isLoadingMoreOpenRequirements.collectAsStateWithLifecycle()
    val myCaseRequirementsState by vm.myCaseRequirementsState.collectAsStateWithLifecycle()
    val myCaseBidsState by vm.myCaseBidsState.collectAsStateWithLifecycle()
    val selectedRequirementBidsState by vm.selectedRequirementBidsState.collectAsStateWithLifecycle()

    LaunchedEffect(isAdmin, adminModeActive, backupSchedule.enabled, backupSchedule.nextScheduledAtMillis) {
        if (isAdmin && adminModeActive && backupSchedule.enabled) {
            vm.checkAndRunDueScheduledBackup(context)
        }
    }

    val myNotifications = (myNotificationsState as? UiState.Success)?.data.orEmpty()
    val userUnreadCount = remember(myNotifications) { myNotifications.count { !it.read } }
    val adminNotifications = (adminNotificationsState as? UiState.Success)?.data.orEmpty()
    val adminUnreadCount = remember(adminNotifications) { adminNotifications.count { !it.read } }

    // Android 13+ (API 33+) runtime notification permission + native status-bar alert engine
    var hasNotificationPermission by remember {
        mutableStateOf(AppNotificationHelper.hasNotificationPermission(context))
    }
    val notifPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotificationPermission = granted || AppNotificationHelper.hasNotificationPermission(context)
        if (granted) {
            AppNotificationHelper.ensureChannels(context)
            vm.showMessage("Device notification alerts enabled.")
        } else {
            vm.showMessage("In-app notifications stay active. Enable system alerts anytime in Notifications Center.")
        }
    }
    val requestSystemNotifications: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            AppNotificationHelper.ensureChannels(context)
            hasNotificationPermission = true
        }
    }

    LaunchedEffect(Unit) {
        AppNotificationHelper.ensureChannels(context)
    }

    // Deliver native Android status-bar notification whenever a brand-new unread notification arrives in real time
    val seenUserNotifIds = remember(user.uid) { mutableSetOf<String>() }
    var initializedUserNotifs by remember(user.uid) { mutableStateOf(false) }
    LaunchedEffect(myNotificationsState) {
        if (myNotificationsState is UiState.Success) {
            val list = (myNotificationsState as UiState.Success<List<AppNotification>>).data
            if (!initializedUserNotifs) {
                seenUserNotifIds.addAll(list.map { it.id })
                initializedUserNotifs = true
            } else {
                list.filter { !it.read && it.id !in seenUserNotifIds }.forEach { item ->
                    seenUserNotifIds.add(item.id)
                    AppNotificationHelper.showSystemNotification(context, item)
                }
            }
        }
    }

    val seenAdminNotifIds = remember(user.uid) { mutableSetOf<String>() }
    var initializedAdminNotifs by remember(user.uid) { mutableStateOf(false) }
    LaunchedEffect(adminNotificationsState, isAdmin) {
        if (isAdmin && adminNotificationsState is UiState.Success) {
            val list = (adminNotificationsState as UiState.Success<List<AppNotification>>).data
            if (!initializedAdminNotifs) {
                seenAdminNotifIds.addAll(list.map { it.id })
                initializedAdminNotifs = true
            } else {
                list.filter { !it.read && it.id !in seenAdminNotifIds }.forEach { item ->
                    seenAdminNotifIds.add(item.id)
                    AppNotificationHelper.showSystemNotification(context, item)
                }
            }
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    val isSubmittingRegistration by vm.isSubmittingRegistration.collectAsStateWithLifecycle()
    var activeTab by remember { mutableStateOf(MainTab.HOME) }
    var subScreen by remember { mutableStateOf<ActiveSubScreen>(ActiveSubScreen.None) }
    var showLocationPicker by remember { mutableStateOf(false) }
    var postAuthRegistrationRole by remember { mutableStateOf<UserRole?>(null) }
    var showAdminLegalCenter by remember { mutableStateOf(false) }
    var showAdminNotifications by remember { mutableStateOf(false) }
    var showAdminUserManual by remember { mutableStateOf(false) }
    var requestedAdminSection by remember { mutableStateOf<AdminSection?>(null) }

    // Vault Lock & Payment Confirmation PIN gate states
    var sessionUnlocked by remember { mutableStateOf(false) }
    var pendingPinAction by remember { mutableStateOf<PendingPaymentPinAction?>(null) }

    val requestPaymentPin: (String, String, () -> Unit) -> Unit = { title, subtitle, onAuthorized ->
        pendingPinAction = PendingPaymentPinAction(title, subtitle, onAuthorized)
    }

    LaunchedEffect(pendingRegistration, userProfileState) {
        if (pendingRegistration != null && userProfileState is UiState.Success) {
            vm.submitManualRegistration(pendingRegistration) {
                onPendingRegistrationConsumed()
            }
        }
    }

    LaunchedEffect(securityRefreshSignal) {
        if (securityRefreshSignal > 0) {
            vm.refreshAdminAuthSecurity(syncEmailToFirestore = true)
        }
    }

    LaunchedEffect(snackbarMsg) {
        val msg = snackbarMsg
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            vm.consumeSnackbar()
        }
    }

    val performSignOut: () -> Unit = {
        signOut(
            credentialManager = credentialManager,
            scope = scope,
            onSignOutStarting = onSignedOut,
            onSignOutComplete = onSignedOut
        )
    }

    val openSubmitEnquirySafely: (AdvocateProfile) -> Unit = { adv ->
        if (adv.id == vm.currentUserId || adv.userId == vm.currentUserId) {
            vm.showMessage("You cannot submit a legal enquiry to your own Advocate profile.")
        } else {
            subScreen = ActiveSubScreen.SubmitEnquiry(adv)
        }
    }

    val openMatterWorkspace: (LegalEnquiry) -> Unit = { enq ->
        vm.openMatterWorkspace(enq.id)
        subScreen = ActiveSubScreen.MatterWorkspace(enq.id)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // 0. App Lock Vault Overlay (Biometric / Device Credential / 4-digit Salted PBKDF2 PIN)
        if (preferences.appLockEnabled && preferences.hasAppPin && !sessionUnlocked) {
            AppLockOverlayScreen(
                preferences = preferences,
                onUnlocked = {
                    sessionUnlocked = true
                    vm.logSecurityAuditEvent("APP_VAULT_UNLOCKED", "User unlocked local Security Vault.")
                },
                onPinFailed = { currentAttempts ->
                    scope.launch { preferencesManager.recordPinFailure(currentAttempts) }
                    vm.logSecurityAuditEvent(
                        "APP_PIN_FAILED",
                        "Incorrect App Vault PIN attempt #${currentAttempts + 1}.",
                        severity = "WARNING"
                    )
                },
                onPinVerifiedReset = {
                    scope.launch { preferencesManager.resetPinFailures() }
                },
                onForgotPinSignOut = {
                    scope.launch {
                        preferencesManager.clearAllPinSecurity()
                        sessionUnlocked = true
                        performSignOut()
                    }
                }
            )
        } else if (adminModeActive && isAdmin) {
            // 1. Super Admin Console Full-Screen Mode (with Admin Notifications, User Manual & Legal Policies overlays)
            when {
                showAdminNotifications -> {
                    NotificationsCenterScreen(
                        notificationsState = adminNotificationsState,
                        title = "Super Admin Alerts",
                        subtitle = "New registrations, Bar verifications, payment disputes, escrow & grievances",
                        hasSystemPermission = hasNotificationPermission,
                        onRequestSystemPermission = requestSystemNotifications,
                        onMarkRead = { vm.markNotificationRead(it) },
                        onMarkAllRead = { vm.markAllNotificationsRead(it) },
                        onDeleteNotification = { vm.deleteNotification(it) },
                        onOpenNotificationTarget = { notif ->
                            requestedAdminSection = when (NotificationCategory.fromWire(notif.category)) {
                                NotificationCategory.CASE_MARKET -> AdminSection.CASE_MARKET
                                NotificationCategory.DISPUTE -> AdminSection.DISPUTES
                                NotificationCategory.PAYMENT -> AdminSection.PAYMENTS
                                NotificationCategory.VERIFICATION -> AdminSection.VERIFICATIONS
                                NotificationCategory.GRIEVANCE -> AdminSection.COMPLAINTS
                                NotificationCategory.ACCOUNT -> AdminSection.USERS
                                NotificationCategory.ENQUIRY,
                                NotificationCategory.MILESTONE,
                                NotificationCategory.AGREEMENT,
                                NotificationCategory.CHAT,
                                NotificationCategory.DOCUMENT -> AdminSection.DATA_MANAGER
                            }
                            showAdminNotifications = false
                        },
                        onBack = { showAdminNotifications = false }
                    )
                }

                showAdminUserManual -> {
                    UserManualAndFlowScreen(
                        initialLanguage = preferences.languageCode,
                        onBack = { showAdminUserManual = false }
                    )
                }

                showAdminLegalCenter -> {
                    LegalComplianceCenterScreen(
                        isAuthenticated = true,
                        consentsState = myConsentsState,
                        onRecordConsent = { vm.recordDpdpConsent(it) },
                        onWithdrawConsent = { id, scope -> vm.withdrawDpdpConsent(id, scope) },
                        onShowMessage = { vm.showMessage(it) },
                        onBack = { showAdminLegalCenter = false }
                    )
                }

                else -> {
                    SuperAdminConsoleHost(
                        vm = vm,
                        context = context,
                        credentialManager = credentialManager,
                        preferences = preferences,
                        allReviews = allReviews,
                        complianceConfig = complianceConfig,
                        adminUnreadCount = adminUnreadCount,
                        liveUserProfile = (userProfileState as? UiState.Success)?.data,
                        backupSchedule = backupSchedule,
                        selectedDisputeEntries = (selectedDisputeEntriesState as? UiState.Success)?.data.orEmpty(),
                        requestedAdminSection = requestedAdminSection,
                        onConsumeRequestedSection = { requestedAdminSection = null },
                        onOpenLegalCenter = { showAdminLegalCenter = true },
                        onOpenAdminNotifications = { showAdminNotifications = true },
                        onOpenUserManual = { showAdminUserManual = true },
                        onRequirePaymentPin = { label, onOk ->
                            pendingPinAction = PendingPaymentPinAction(
                                title = "Admin Wallet PIN Verification",
                                subtitle = label,
                                onAuthorized = onOk
                            )
                        },
                        onSignOutAndRelogin = performSignOut,
                        onExitAdminConsole = {
                            showAdminLegalCenter = false
                            showAdminNotifications = false
                            showAdminUserManual = false
                            vm.setAdminMode(false)
                        }
                    )
                }
            }
        } else {
            // 2. Profile Loading / Role Selection / Suspended Gate
            when (val pState = userProfileState) {
                is UiState.Loading -> {
                    SplashLoadingScreen()
                }

                is UiState.Error -> {
                    val isPermissionIssue = pState.message.contains("PERMISSION_DENIED", ignoreCase = true) ||
                        pState.message.contains("UNAUTHENTICATED", ignoreCase = true) ||
                        pState.message.contains("insufficient permissions", ignoreCase = true)
                    Scaffold(contentWindowInsets = WindowInsets.safeDrawing) { inner ->
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(inner)
                                .padding(24.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Filled.SyncProblem,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(48.dp)
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = "Account Sync Error",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = if (isPermissionIssue) {
                                    "Your secure login session took a moment to sync with the server. Tap Retry Sync to refresh your session and continue."
                                } else {
                                    pState.message
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            if (isPermissionIssue) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = pState.message,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.outline,
                                    textAlign = TextAlign.Center
                                )
                            }
                            Spacer(modifier = Modifier.height(20.dp))
                            Button(
                                onClick = { vm.retryAccountSync() },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .widthIn(max = 320.dp)
                                    .height(48.dp)
                                    .testTag("retry_account_sync_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Retry Sync")
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedButton(
                                onClick = performSignOut,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .widthIn(max = 320.dp)
                                    .height(48.dp)
                                    .testTag("sync_error_sign_out_button")
                            ) {
                                Text(strings.signOut)
                            }
                        }
                    }
                }

                is UiState.Success -> {
                    val profile = pState.data
                    if (pendingRegistration != null || isSubmittingRegistration) {
                        SplashLoadingScreen()
                    } else if (profile == null) {
                        when (postAuthRegistrationRole) {
                            UserRole.CLIENT -> ClientRegistrationScreen(
                                isAuthenticated = true,
                                defaultName = vm.currentUserDisplayName,
                                authenticatedEmail = vm.currentUserEmail,
                                selectedLanguage = preferences.languageCode,
                                isSubmitting = isSubmittingRegistration,
                                onBack = { postAuthRegistrationRole = null },
                                onAuthenticatedSubmit = { reg ->
                                    vm.submitManualRegistration(reg) { ok ->
                                        if (ok) postAuthRegistrationRole = null
                                    }
                                },
                                onGoogleAuthAndRegister = { _, _ -> }
                            )

                            UserRole.ADVOCATE -> AdvocateRegistrationScreen(
                                isAuthenticated = true,
                                defaultName = vm.currentUserDisplayName,
                                authenticatedEmail = vm.currentUserEmail,
                                selectedLanguage = preferences.languageCode,
                                isSubmitting = isSubmittingRegistration,
                                onBack = { postAuthRegistrationRole = null },
                                onAuthenticatedSubmit = { reg ->
                                    vm.submitManualRegistration(reg) { ok ->
                                        if (ok) postAuthRegistrationRole = null
                                    }
                                },
                                onGoogleAuthAndRegister = { _, _ -> }
                            )

                            UserRole.AGENT -> AgentRegistrationScreen(
                                isAuthenticated = true,
                                defaultName = vm.currentUserDisplayName,
                                authenticatedEmail = vm.currentUserEmail,
                                selectedLanguage = preferences.languageCode,
                                isSubmitting = isSubmittingRegistration,
                                onBack = { postAuthRegistrationRole = null },
                                onAuthenticatedSubmit = { reg ->
                                    vm.submitManualRegistration(reg) { ok ->
                                        if (ok) postAuthRegistrationRole = null
                                    }
                                },
                                onGoogleAuthAndRegister = { _, _ -> }
                            )

                            null -> RoleSelectionScreen(
                                defaultName = vm.currentUserDisplayName,
                                email = vm.currentUserEmail,
                                isAdmin = isAdmin,
                                onOpenAdminDirectly = { vm.setAdminMode(true) },
                                onSelectRoleToRegister = { role -> postAuthRegistrationRole = role },
                                onSignOut = performSignOut
                            )
                        }
                    } else if (profile.accountStatus == "SUSPENDED" && !isAdmin) {
                        val semantic = MaterialTheme.appColors
                        Scaffold(contentWindowInsets = WindowInsets.safeDrawing) { inner ->
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(inner)
                                    .padding(24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                PremiumSurfaceCard(
                                    modifier = Modifier.widthIn(max = 500.dp),
                                    accentBorder = semantic.error.copy(alpha = 0.45f)
                                ) {
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Surface(
                                            shape = CircleShape,
                                            color = semantic.errorBg,
                                            modifier = Modifier.size(64.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = Icons.Filled.Block,
                                                    contentDescription = "Suspended",
                                                    tint = semantic.error,
                                                    modifier = Modifier.size(34.dp)
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.height(16.dp))
                                        Text(
                                            "Account Suspended",
                                            style = MaterialTheme.typography.headlineSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(
                                            text = "Your account has been suspended by the Hire Advocate Super Admin for compliance or security review.",
                                            style = MaterialTheme.typography.bodyMedium,
                                            textAlign = TextAlign.Center,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Spacer(modifier = Modifier.height(20.dp))
                                        PremiumPrimaryButton(
                                            text = strings.signOut,
                                            onClick = performSignOut,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        // 3. Full-Screen Sub-Screens with BackHandler
                        when (val active = subScreen) {
                            is ActiveSubScreen.AdvocateDetail -> {
                                val liveAdvocate = (nearbyAdvocatesState as? UiState.Success)
                                    ?.data
                                    ?.firstOrNull { it.advocate.id == active.advocate.id }
                                    ?.advocate
                                    ?: active.advocate
                                AdvocateDetailScreen(
                                    advocate = liveAdvocate,
                                    currentUserId = vm.currentUserId,
                                    userLocation = activeLocation,
                                    isFavorite = liveAdvocate.id in favoriteAdvocateIds,
                                    reviews = reviewsByAdvocate[liveAdvocate.id].orEmpty(),
                                    publicRatingsEnabled = complianceConfig.publicRatingsEnabled,
                                    onToggleFavorite = {
                                        vm.toggleFavoriteAdvocate(liveAdvocate.id, liveAdvocate.fullName)
                                    },
                                    onSubmitEnquiry = { openSubmitEnquirySafely(liveAdvocate) },
                                    onReportAdvocate = { cat, desc ->
                                        vm.submitComplaint(
                                            targetUserId = liveAdvocate.userId.ifBlank { liveAdvocate.id },
                                            targetName = liveAdvocate.fullName,
                                            category = cat,
                                            description = desc
                                        )
                                    },
                                    onBack = { subScreen = ActiveSubScreen.None }
                                )
                            }

                            is ActiveSubScreen.SubmitEnquiry -> {
                                SubmitLegalEnquiryScreen(
                                    advocate = active.advocate,
                                    isAgentMode = profile.role == UserRole.AGENT.wireValue,
                                    defaultState = activeLocation.state,
                                    defaultDistrict = activeLocation.district,
                                    onSubmit = { subject, area, desc, state, district, court, conflict, channel, attachments, clientForAgent ->
                                        vm.submitEnquiry(
                                            advocate = active.advocate,
                                            subject = subject,
                                            practiceArea = area,
                                            description = desc,
                                            state = state,
                                            district = district,
                                            courtName = court,
                                            conflictParty = conflict,
                                            preferredChannel = channel,
                                            attachmentNames = attachments.map { it.fileName },
                                            attachments = attachments,
                                            onBehalfOfClientName = clientForAgent,
                                            onSuccess = {
                                                subScreen = ActiveSubScreen.None
                                                activeTab = if (profile.role == UserRole.CLIENT.wireValue) MainTab.WORK else MainTab.HOME
                                            }
                                        )
                                    },
                                    onBack = { subScreen = ActiveSubScreen.AdvocateDetail(active.advocate) }
                                )
                            }

                            is ActiveSubScreen.Chat -> {
                                val liveEnquiry = (myEnquiriesState as? UiState.Success)
                                    ?.data
                                    ?.firstOrNull { it.id == active.enquiry.id }
                                    ?: active.enquiry
                                EnquiryChatScreen(
                                    enquiry = liveEnquiry,
                                    messagesState = activeChatMessages,
                                    currentUserId = vm.currentUserId,
                                    onSendMessage = { body, attachment ->
                                        vm.sendMessage(liveEnquiry, body, attachment)
                                    },
                                    onMarkRead = { msgId -> vm.markMessageRead(liveEnquiry.id, msgId) },
                                    onReportUser = { targetUid, targetName, cat, desc ->
                                        vm.submitComplaint(targetUid, targetName, cat, desc)
                                    },
                                    onBlockOrUnblockUser = { targetUid, targetName, block ->
                                        vm.blockOrUnblockEnquiryUser(liveEnquiry, targetUid, targetName, block)
                                    },
                                    onOpenWorkspace = { openMatterWorkspace(liveEnquiry) },
                                    onShowToast = { vm.showMessage(it) },
                                    onBack = {
                                        vm.openChatForEnquiry(null)
                                        subScreen = ActiveSubScreen.None
                                    }
                                )
                            }

                            is ActiveSubScreen.MessagesList -> {
                                BackHandler { subScreen = ActiveSubScreen.None }
                                Scaffold(
                                    contentWindowInsets = WindowInsets.safeDrawing,
                                    topBar = {
                                        PremiumSubScreenTopBar(
                                            title = strings.navMessages,
                                            subtitle = "Confidential Client–Advocate Chats",
                                            onBack = { subScreen = ActiveSubScreen.None },
                                            backTestTag = "messages_subscreen_back_btn"
                                        )
                                    }
                                ) { msgPadding ->
                                    Box(modifier = Modifier.fillMaxSize().padding(msgPadding)) {
                                        MessagesListScreen(
                                            enquiriesState = myEnquiriesState,
                                            currentUserId = vm.currentUserId,
                                            onOpenChat = { enq ->
                                                vm.openChatForEnquiry(enq.id)
                                                subScreen = ActiveSubScreen.Chat(enq)
                                            }
                                        )
                                    }
                                }
                            }

                            is ActiveSubScreen.MatterWorkspace -> {
                                val allEnquiries = (myEnquiriesState as? UiState.Success)?.data.orEmpty()
                                val liveEnquiry = allEnquiries.firstOrNull { it.id == active.enquiryId }
                                val matterPayments = (myPaymentsState as? UiState.Success)
                                    ?.data
                                    .orEmpty()
                                    .filter { it.enquiryId == active.enquiryId }
                                if (liveEnquiry == null) {
                                    BackHandler { subScreen = ActiveSubScreen.None }
                                    if (myEnquiriesState is UiState.Success) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(24.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Column(
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(12.dp)
                                            ) {
                                                Text(
                                                    text = "Matter Unavailable or Archived",
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    text = "This matter could not be found or was removed.",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                Button(onClick = { subScreen = ActiveSubScreen.None }) {
                                                    Text("Go Back")
                                                }
                                            }
                                        }
                                    } else {
                                        SplashLoadingScreen()
                                    }
                                } else {
                                    val matchedAdvocate = (nearbyAdvocatesState as? UiState.Success)
                                        ?.data
                                        ?.firstOrNull { it.advocate.id == liveEnquiry.advocateId || it.advocate.userId == liveEnquiry.advocateId }
                                        ?.advocate
                                        ?: (myAdvocateState as? UiState.Success)?.data?.takeIf {
                                            it.id == liveEnquiry.advocateId || it.userId == liveEnquiry.advocateId
                                        }
                                    MatterWorkspaceScreen(
                                        enquiry = liveEnquiry,
                                        currentUserId = vm.currentUserId,
                                        isAdmin = isAdmin,
                                        milestonesState = workspaceMilestonesState,
                                        documentsState = workspaceDocumentsState,
                                        existingReview = reviewsByEnquiry[liveEnquiry.id],
                                        matterPayments = matterPayments,
                                        onBack = { subScreen = ActiveSubScreen.None },
                                        onOpenChat = {
                                            vm.openChatForEnquiry(liveEnquiry.id)
                                            subScreen = ActiveSubScreen.Chat(liveEnquiry)
                                        },
                                        onOpenPaymentsHub = { subScreen = ActiveSubScreen.Payments },
                                        onCreateMilestone = { title, scopeDesc, amt, due, maxRev, orderIdx ->
                                            vm.createMilestone(liveEnquiry, title, scopeDesc, amt, due, maxRev, orderIdx)
                                        },
                                        onDeleteMilestone = { mId ->
                                            vm.deleteProposedMilestone(liveEnquiry.id, mId)
                                        },
                                        onAdvocateUpdateMilestone = { mId, nextSt, note, file ->
                                            vm.advocateUpdateMilestoneWork(liveEnquiry.id, mId, nextSt, note, file)
                                        },
                                        onClientRequestRevision = { milestone, feedback ->
                                            vm.clientRequestMilestoneRevision(liveEnquiry.id, milestone, feedback)
                                        },
                                        onFundMilestoneEscrow = { milestone, applyGst18, method ->
                                            vm.fundMilestoneEscrow(liveEnquiry, milestone, applyGst18, method)
                                        },
                                        onReleaseMilestoneEscrow = { payment ->
                                            vm.releaseEscrowToAdvocate(payment)
                                        },
                                        onSignAgreement = { isAdv, terms, totalFee, maxRev, includeLogo, logoUrl ->
                                            vm.signDigitalAgreement(liveEnquiry, isAdv, terms, totalFee, maxRev, includeLogo, logoUrl)
                                        },
                                        advocateProfile = matchedAdvocate,
                                        onSaveAdvocateChamberLogo = { logo ->
                                            vm.updateAdvocateChamberLogo(logo)
                                        },
                                        onUpdateAgreementLogo = { logo, include ->
                                            vm.updateEnquiryAgreementLogo(liveEnquiry.id, logo, include)
                                        },
                                        onUpdateCourtTracking = { courtName, cnr, code, sci, isPil ->
                                            vm.updateEnquiryCourtTracking(liveEnquiry.id, courtName, cnr, code, sci, isPil)
                                        },
                                        onUploadCaseDocument = { title, category, attachment, notes ->
                                            vm.uploadCaseDocument(liveEnquiry, title, category, attachment, notes)
                                        },
                                        onDeleteCaseDocument = { docId ->
                                            vm.deleteCaseDocument(liveEnquiry.id, docId)
                                        },
                                        onSubmitReview = { rating, comment ->
                                            vm.submitAdvocateReview(liveEnquiry, rating, comment)
                                        },
                                        onClientAdvanceStatus = { nextStatus ->
                                            vm.clientAdvanceEnquiry(liveEnquiry.id, nextStatus)
                                        },
                                        onShowMessage = { vm.showMessage(it) },
                                        onRequirePaymentPin = requestPaymentPin
                                    )
                                }
                            }

                            is ActiveSubScreen.Payments -> {
                                EscrowPaymentHubScreen(
                                    paymentsState = myPaymentsState,
                                    enquiries = (myEnquiriesState as? UiState.Success)?.data.orEmpty(),
                                    currentRole = UserRole.fromWire(profile.role),
                                    currentUserId = vm.currentUserId,
                                    onBack = { subScreen = ActiveSubScreen.None },
                                    onCreateInvoice = { enq, baseAmt, desc, applyGst18 ->
                                        vm.createInvoice(enq, baseAmt, desc, applyGst18)
                                    },
                                    onFundPendingEscrow = { payment, method, scenario, payerHint, idemKey ->
                                        vm.fundPendingInvoiceEscrow(payment, method, scenario, payerHint, idemKey)
                                    },
                                    onReleaseEscrow = { payment ->
                                        vm.releaseEscrowToAdvocate(payment)
                                    },
                                    onIssueAdvocateRefund = { payment, refundAmt, reason ->
                                        vm.issueAdvocateRefundToClient(payment, refundAmt, reason)
                                    },
                                    onClientDisputeOrRefundRequest = { payment, status, reason ->
                                        vm.updatePaymentByClient(payment, status, payment.paymentReference, reason)
                                    },
                                    onAdvocateAcknowledgePaid = { payment, ref ->
                                        vm.acknowledgePaymentByAdvocate(payment, ref)
                                    },
                                    onRequirePaymentPin = requestPaymentPin,
                                    activeGatewayProvider = PaymentGatewayProvider.fromWire(complianceConfig.paymentGatewayProvider),
                                    razorpayWorkerUrl = complianceConfig.razorpayWorkerUrl,
                                    razorpayBusy = razorpayBusy,
                                    onPayWithRazorpay = { payment ->
                                        val act = context.findActivity()
                                        if (act != null) {
                                            vm.startRazorpayCheckoutForPendingInvoice(act, payment)
                                        }
                                    },
                                    advocateWallet = advocateWalletSummary,
                                    clientRefundWallet = clientRefundWalletSummary,
                                    payoutMethodsState = myPayoutMethodsState,
                                    withdrawalsState = myWithdrawalsState,
                                    defaultAccountHolderName = (myAdvocateState as? UiState.Success)?.data?.fullName
                                        ?.takeIf { it.isNotBlank() }
                                        ?: profile.displayName,
                                    onAddBankPayoutMethod = { holder, bank, acc, ifsc, type, def ->
                                        vm.addBankPayoutMethod(holder, bank, acc, ifsc, type, def)
                                    },
                                    onAddUpiPayoutMethod = { holder, upi, def ->
                                        vm.addUpiPayoutMethod(holder, upi, def)
                                    },
                                    onUpdateBankPayoutMethod = { existing, holder, bank, acc, ifsc, type, def ->
                                        vm.updateBankPayoutMethod(existing, holder, bank, acc, ifsc, type, def)
                                    },
                                    onUpdateUpiPayoutMethod = { existing, holder, upi, def ->
                                        vm.updateUpiPayoutMethod(existing, holder, upi, def)
                                    },
                                    onSetDefaultPayoutMethod = { vm.setDefaultPayoutMethod(it) },
                                    onDeletePayoutMethod = { vm.deletePayoutMethod(it) },
                                    onRequestWithdrawal = { method, amt ->
                                        vm.requestPayoutWithdrawal(method, amt)
                                    },
                                    onCancelWithdrawal = { wd ->
                                        vm.cancelRequestedWithdrawal(wd)
                                    },
                                    disputes = (myDisputesState as? UiState.Success)?.data.orEmpty(),
                                    onOpenDisputeCenter = { dispId, payId ->
                                        subScreen = ActiveSubScreen.DisputeCenter(
                                            initialDisputeId = dispId,
                                            initialPaymentId = payId
                                        )
                                    }
                                )
                            }

                            is ActiveSubScreen.DisputeCenter -> {
                                DisputeCenterScreen(
                                    currentUserId = vm.currentUserId,
                                    disputes = (myDisputesState as? UiState.Success)?.data.orEmpty(),
                                    payments = (myPaymentsState as? UiState.Success)?.data.orEmpty(),
                                    selectedDisputeEntries = (selectedDisputeEntriesState as? UiState.Success)?.data.orEmpty(),
                                    initialDisputeId = active.initialDisputeId,
                                    initialPaymentId = active.initialPaymentId,
                                    onSelectDispute = { vm.selectDispute(it) },
                                    onOpenDispute = { pay, reason, summary, refundInr, onOpened ->
                                        vm.openEscrowDispute(pay, reason, summary, refundInr, onOpened)
                                    },
                                    onSubmitCounterOffer = { disp, refundInr, note ->
                                        vm.submitDisputeCounterOffer(disp, refundInr, note)
                                    },
                                    onSubmitEvidence = { disp, cat, title, body, ref, confirmed ->
                                        vm.submitDisputeEvidence(disp, cat, title, body, ref, confirmed)
                                    },
                                    onRequestAdjournment = { disp, reason ->
                                        vm.requestDisputeAdjournment(disp, reason)
                                    },
                                    onEscalateStage = { disp, note ->
                                        vm.escalateDisputeStage(disp, note)
                                    },
                                    onAcceptOffer = { disp, pay ->
                                        vm.acceptDisputeOffer(disp, pay)
                                    },
                                    onWithdrawDispute = { disp, reason ->
                                        vm.withdrawDispute(disp, reason)
                                    },
                                    onOpenGrievanceCenter = { subScreen = ActiveSubScreen.GrievanceCenter },
                                    onNotify = { vm.showMessage(it) },
                                    onBack = { subScreen = ActiveSubScreen.Payments }
                                )
                            }

                            is ActiveSubScreen.SecurityCenter -> {
                                SecurityCenterScreen(
                                    preferences = preferences,
                                    onBack = { subScreen = ActiveSubScreen.None },
                                    onToggleAppLock = { enabled ->
                                        scope.launch { preferencesManager.setAppLockEnabled(enabled) }
                                        if (enabled) sessionUnlocked = true
                                        vm.logSecurityAuditEvent(
                                            "APP_LOCK_TOGGLED",
                                            "App Vault Lock ${if (enabled) "enabled" else "disabled"}."
                                        )
                                    },
                                    onSaveAppPin = { record ->
                                        scope.launch { preferencesManager.saveAppPin(record) }
                                        sessionUnlocked = true
                                        vm.showMessage("App Vault PIN sealed with PBKDF2-HMAC-SHA256.")
                                        vm.logSecurityAuditEvent("APP_PIN_UPDATED", "User created or rotated App Vault PIN.")
                                    },
                                    onToggleBiometric = { enabled ->
                                        scope.launch { preferencesManager.setBiometricEnabled(enabled) }
                                        vm.logSecurityAuditEvent(
                                            "BIOMETRIC_TOGGLED",
                                            "Biometric unlock ${if (enabled) "enabled" else "disabled"}."
                                        )
                                    },
                                    onToggleScreenshotShield = { enabled ->
                                        scope.launch { preferencesManager.setScreenshotProtectionEnabled(enabled) }
                                        vm.showMessage(
                                            if (enabled) "Screenshot & App Switcher Shield enabled."
                                            else "Screenshot Shield disabled."
                                        )
                                        vm.logSecurityAuditEvent(
                                            "SCREENSHOT_SHIELD_TOGGLED",
                                            "FLAG_SECURE screenshot protection ${if (enabled) "enabled" else "disabled"}."
                                        )
                                    },
                                    onSavePaymentPin = { record ->
                                        scope.launch { preferencesManager.savePaymentPin(record) }
                                        vm.showMessage("Payment Confirmation PIN sealed on device.")
                                        vm.logSecurityAuditEvent("PAYMENT_PIN_UPDATED", "User created or rotated Payment Confirmation PIN.")
                                    },
                                    onLockNow = {
                                        sessionUnlocked = false
                                        subScreen = ActiveSubScreen.None
                                        vm.logSecurityAuditEvent("APP_VAULT_LOCKED_MANUALLY", "User manually locked the app vault.")
                                    }
                                )
                            }

                            is ActiveSubScreen.EditAdvocateProfile -> {
                                BackHandler { subScreen = ActiveSubScreen.None }
                                Scaffold(
                                    contentWindowInsets = WindowInsets.safeDrawing.exclude(WindowInsets.ime),
                                    topBar = {
                                        PremiumSubScreenTopBar(
                                            title = "Advocate Professional Profile",
                                            subtitle = "Bar Council Credentials & Chambers",
                                            onBack = { subScreen = ActiveSubScreen.None }
                                        )
                                    }
                                ) { innerPadding ->
                                    Box(modifier = Modifier.padding(innerPadding)) {
                                        AdvocateProfileFormScreen(
                                            existing = (myAdvocateState as? UiState.Success)?.data,
                                            defaultName = profile.displayName,
                                            isAdminOnboarding = false,
                                            onSave = { advProfile ->
                                                vm.saveOwnAdvocateProfile(advProfile)
                                                subScreen = ActiveSubScreen.None
                                            },
                                            onCancel = { subScreen = ActiveSubScreen.None }
                                        )
                                    }
                                }
                            }

                            is ActiveSubScreen.CaseDiary -> {
                                val advProfile = (myAdvocateState as? UiState.Success)?.data
                                val advEnquiries = (myEnquiriesState as? UiState.Success)?.data.orEmpty()
                                    .filter { it.advocateId == vm.currentUserId }
                                com.example.ui.screens.CaseDiaryListScreen(
                                    diaryState = caseDiaryState,
                                    enquiries = advEnquiries,
                                    initialBucket = active.initialBucket,
                                    defaultState = advProfile?.state?.ifBlank { profile.state ?: "Gujarat" } ?: (profile.state ?: "Gujarat"),
                                    defaultDistrict = advProfile?.district?.ifBlank { profile.district.orEmpty() } ?: profile.district.orEmpty(),
                                    onBack = { subScreen = ActiveSubScreen.None },
                                    onOpenDetail = { id -> subScreen = ActiveSubScreen.CaseDiaryDetail(id) },
                                    onSaveEntry = { entry, sync, onSaved ->
                                        vm.saveCaseDiaryEntry(entry, sync, onSaved)
                                    },
                                    onShowMessage = { vm.showMessage(it) }
                                )
                            }

                            is ActiveSubScreen.CaseDiaryDetail -> {
                                val allDiary = (caseDiaryState as? UiState.Success)?.data.orEmpty()
                                val liveEntry = allDiary.firstOrNull { it.id == active.entryId }
                                val advEnquiries = (myEnquiriesState as? UiState.Success)?.data.orEmpty()
                                    .filter { it.advocateId == vm.currentUserId }
                                if (liveEntry == null) {
                                    LaunchedEffect(active.entryId, caseDiaryState) {
                                        if (caseDiaryState is UiState.Success) {
                                            subScreen = ActiveSubScreen.CaseDiary()
                                        }
                                    }
                                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                        CircularProgressIndicator()
                                    }
                                } else {
                                    com.example.ui.screens.DiaryCaseDetailScreen(
                                        entry = liveEntry,
                                        availableEnquiries = advEnquiries,
                                        alreadyLinkedIds = allDiary.mapNotNull { it.linkedEnquiryId }.toSet(),
                                        onBack = { subScreen = ActiveSubScreen.CaseDiary() },
                                        onSaveEntry = { updated, sync ->
                                            vm.saveCaseDiaryEntry(updated, sync)
                                        },
                                        onLogHearing = { rec, nextStage, nextDate, nextPurpose, nextItem, disposed, sync ->
                                            vm.logDiaryHearing(liveEntry, rec, nextStage, nextDate, nextPurpose, nextItem, disposed, sync)
                                        },
                                        onDelete = {
                                            vm.deleteCaseDiaryEntry(liveEntry.id) {
                                                subScreen = ActiveSubScreen.CaseDiary()
                                            }
                                        },
                                        onShowMessage = { vm.showMessage(it) }
                                    )
                                }
                            }

                            is ActiveSubScreen.LegalCenter -> {
                                LegalComplianceCenterScreen(
                                    isAuthenticated = true,
                                    initialDocumentId = active.initialDocId,
                                    consentsState = myConsentsState,
                                    onRecordConsent = { vm.recordDpdpConsent(it) },
                                    onWithdrawConsent = { id, scope -> vm.withdrawDpdpConsent(id, scope) },
                                    onOpenGrievanceCenter = { subScreen = ActiveSubScreen.GrievanceCenter },
                                    onShowMessage = { vm.showMessage(it) },
                                    onBack = { subScreen = ActiveSubScreen.None }
                                )
                            }

                            is ActiveSubScreen.GrievanceCenter -> {
                                GrievanceRedressalScreen(
                                    complaintsState = myComplaintsState,
                                    defaultRole = profile.role,
                                    onFileGrievance = { track, category, targetName, description ->
                                        vm.submitComplaint(
                                            targetUserId = "platform",
                                            targetName = targetName,
                                            category = category,
                                            description = description,
                                            grievanceTrack = track
                                        )
                                    },
                                    onBack = { subScreen = ActiveSubScreen.None }
                                )
                            }

                            is ActiveSubScreen.Notifications -> {
                                NotificationsCenterScreen(
                                    notificationsState = myNotificationsState,
                                    title = "Notifications Center",
                                    subtitle = "Real-time updates for payments, cases, agreements & account",
                                    hasSystemPermission = hasNotificationPermission,
                                    onRequestSystemPermission = requestSystemNotifications,
                                    onMarkRead = { vm.markNotificationRead(it) },
                                    onMarkAllRead = { vm.markAllNotificationsRead(it) },
                                    onDeleteNotification = { vm.deleteNotification(it) },
                                    onOpenNotificationTarget = { notif ->
                                        val allEnqs = (myEnquiriesState as? UiState.Success)?.data.orEmpty()
                                        val matchedEnq = notif.enquiryId?.let { id -> allEnqs.firstOrNull { it.id == id } }
                                        when (NotificationCategory.fromWire(notif.category)) {
                                            NotificationCategory.PAYMENT -> {
                                                subScreen = ActiveSubScreen.Payments
                                            }
                                            NotificationCategory.DISPUTE -> {
                                                subScreen = ActiveSubScreen.DisputeCenter(
                                                    initialPaymentId = notif.paymentId
                                                )
                                            }
                                            NotificationCategory.CHAT -> {
                                                if (matchedEnq != null) {
                                                    vm.openChatForEnquiry(matchedEnq.id)
                                                    subScreen = ActiveSubScreen.Chat(matchedEnq)
                                                } else {
                                                    subScreen = ActiveSubScreen.None
                                                    activeTab = MainTab.MESSAGES
                                                }
                                            }
                                            NotificationCategory.MILESTONE,
                                            NotificationCategory.AGREEMENT,
                                            NotificationCategory.DOCUMENT,
                                            NotificationCategory.ENQUIRY -> {
                                                if (matchedEnq != null) {
                                                    openMatterWorkspace(matchedEnq)
                                                } else {
                                                    subScreen = ActiveSubScreen.None
                                                    activeTab = if (profile.role == UserRole.CLIENT.wireValue) MainTab.WORK else MainTab.HOME
                                                }
                                            }
                                            NotificationCategory.CASE_MARKET -> {
                                                if (profile.role == UserRole.ADVOCATE.wireValue) {
                                                    if (matchedEnq != null) {
                                                        openMatterWorkspace(matchedEnq)
                                                    } else {
                                                        vm.requestAdvocateMarketTab(if (!notif.bidId.isNullOrBlank()) "MY_BIDS" else "FEED")
                                                        subScreen = ActiveSubScreen.None
                                                        activeTab = MainTab.MARKET
                                                    }
                                                } else {
                                                    notif.requirementId?.let { vm.selectCaseRequirement(it) }
                                                    subScreen = ActiveSubScreen.None
                                                    activeTab = MainTab.MARKET
                                                }
                                            }
                                            NotificationCategory.GRIEVANCE -> {
                                                subScreen = ActiveSubScreen.GrievanceCenter
                                            }
                                            NotificationCategory.VERIFICATION -> {
                                                if (profile.role == UserRole.ADVOCATE.wireValue) {
                                                    subScreen = ActiveSubScreen.EditAdvocateProfile
                                                } else {
                                                    subScreen = ActiveSubScreen.None
                                                }
                                            }
                                            NotificationCategory.ACCOUNT -> {
                                                subScreen = ActiveSubScreen.None
                                                activeTab = MainTab.PROFILE
                                            }
                                        }
                                    },
                                    onBack = { subScreen = ActiveSubScreen.None }
                                )
                            }

                            is ActiveSubScreen.UserManual -> {
                                UserManualAndFlowScreen(
                                    initialLanguage = preferences.languageCode,
                                    onBack = { subScreen = ActiveSubScreen.None }
                                )
                            }

                            ActiveSubScreen.None -> {
                                // 4. Primary Role-Based Workspace Shell
                                val role = UserRole.fromWire(profile.role)
                                val tabs = when (role) {
                                    UserRole.CLIENT -> listOf(
                                        Triple(MainTab.HOME, strings.navHome, Icons.Filled.Home),
                                        Triple(MainTab.DISCOVER, strings.navDiscover, Icons.Filled.Search),
                                        Triple(MainTab.MARKET, strings.navMarket, Icons.Filled.Storefront),
                                        Triple(MainTab.WORK, strings.navMyWork, Icons.Filled.WorkHistory),
                                        Triple(MainTab.PROFILE, strings.navProfile, Icons.Filled.Person)
                                    )

                                    UserRole.ADVOCATE -> listOf(
                                        Triple(MainTab.HOME, "Workspace", Icons.Filled.Gavel),
                                        Triple(MainTab.DISCOVER, strings.navDiscover, Icons.Filled.Search),
                                        Triple(MainTab.MARKET, strings.navMarket, Icons.Filled.Storefront),
                                        Triple(MainTab.WORK, "Wallet", Icons.Filled.Payments),
                                        Triple(MainTab.PROFILE, strings.navProfile, Icons.Filled.Person)
                                    )

                                    UserRole.AGENT -> listOf(
                                        Triple(MainTab.HOME, "Agent Hub", Icons.Filled.Badge),
                                        Triple(MainTab.DISCOVER, strings.navDiscover, Icons.Filled.Search),
                                        Triple(MainTab.MARKET, strings.navMarket, Icons.Filled.Storefront),
                                        Triple(MainTab.WORK, "Wallet", Icons.Filled.AccountBalanceWallet),
                                        Triple(MainTab.PROFILE, strings.navProfile, Icons.Filled.Person)
                                    )
                                }

                                // Return to Home tab on hardware back when on another bottom tab
                                BackHandler(enabled = activeTab != MainTab.HOME) {
                                    activeTab = MainTab.HOME
                                }

                                val semantic = MaterialTheme.appColors
                                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                                    val useNavigationRail = maxWidth >= 720.dp

                                    Scaffold(
                                        contentWindowInsets = WindowInsets.safeDrawing.exclude(WindowInsets.ime),
                                        topBar = {
                                            Column {
                                                TopAppBar(
                                                    title = {
                                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                                            BrandCrestBadge(sizeDp = 32)
                                                            Spacer(modifier = Modifier.width(8.dp))
                                                            Column {
                                                                Text(
                                                                    text = strings.appTitle,
                                                                    style = MaterialTheme.typography.titleMedium,
                                                                    fontWeight = FontWeight.Bold,
                                                                    maxLines = 1,
                                                                    overflow = TextOverflow.Ellipsis
                                                                )
                                                                Text(
                                                                    text = "${if (profile.role == "ADMIN") "SUPER ADMIN" else role.name} • ${activeLocation.city}",
                                                                    style = MaterialTheme.typography.labelSmall,
                                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                                    maxLines = 1,
                                                                    overflow = TextOverflow.Ellipsis
                                                                )
                                                            }
                                                        }
                                                    },
                                                    actions = {
                                                        IconButton(
                                                            onClick = { subScreen = ActiveSubScreen.Payments },
                                                            modifier = Modifier.testTag("topbar_wallet_button")
                                                        ) {
                                                            Icon(
                                                                imageVector = Icons.Filled.AccountBalanceWallet,
                                                                contentDescription = "Open My Wallet & Reports",
                                                                tint = semantic.escrow
                                                            )
                                                        }
                                                        IconButton(
                                                            onClick = { subScreen = ActiveSubScreen.MessagesList },
                                                            modifier = Modifier.testTag("topbar_messages_button")
                                                        ) {
                                                            Icon(
                                                                imageVector = Icons.Filled.Forum,
                                                                contentDescription = "Open Messages",
                                                                tint = MaterialTheme.colorScheme.primary
                                                            )
                                                        }
                                                        IconButton(
                                                            onClick = { subScreen = ActiveSubScreen.Notifications },
                                                            modifier = Modifier.testTag("topbar_notifications_button")
                                                        ) {
                                                            BadgedBox(
                                                                badge = {
                                                                    if (userUnreadCount > 0) {
                                                                        Badge(
                                                                            containerColor = semantic.error,
                                                                            contentColor = Color.White
                                                                        ) {
                                                                            Text(if (userUnreadCount > 99) "99+" else userUnreadCount.toString())
                                                                        }
                                                                    }
                                                                }
                                                            ) {
                                                                Icon(
                                                                    imageVector = Icons.Filled.Notifications,
                                                                    contentDescription = "Open Notifications Center ($userUnreadCount unread)",
                                                                    tint = if (userUnreadCount > 0) semantic.error else MaterialTheme.colorScheme.primary
                                                                )
                                                            }
                                                        }
                                                        IconButton(
                                                            onClick = { subScreen = ActiveSubScreen.SecurityCenter },
                                                            modifier = Modifier.testTag("topbar_security_button")
                                                        ) {
                                                            Icon(
                                                                imageVector = Icons.Filled.Shield,
                                                                contentDescription = "Open Security & Privacy Vault",
                                                                tint = if (preferences.screenshotProtectionEnabled || preferences.hasPaymentPin) semantic.escrow else MaterialTheme.colorScheme.primary
                                                            )
                                                        }
                                                        IconButton(
                                                            onClick = { showLocationPicker = true },
                                                            modifier = Modifier.testTag("topbar_location_button")
                                                        ) {
                                                            Icon(
                                                                imageVector = Icons.Filled.LocationOn,
                                                                contentDescription = "Select location",
                                                                tint = MaterialTheme.colorScheme.primary
                                                            )
                                                        }
                                                        if (isAdmin) {
                                                            IconButton(
                                                                onClick = { vm.setAdminMode(true) },
                                                                modifier = Modifier.testTag("topbar_admin_button")
                                                            ) {
                                                                BadgedBox(
                                                                    badge = {
                                                                        if (adminUnreadCount > 0) {
                                                                            Badge(
                                                                                containerColor = semantic.error,
                                                                                contentColor = Color.White
                                                                            ) {
                                                                                Text(if (adminUnreadCount > 99) "99+" else adminUnreadCount.toString())
                                                                            }
                                                                        }
                                                                    }
                                                                ) {
                                                                    Surface(
                                                                        color = semantic.heroMid,
                                                                        shape = RoundedCornerShape(10.dp)
                                                                    ) {
                                                                        Icon(
                                                                            imageVector = Icons.Filled.AdminPanelSettings,
                                                                            contentDescription = "Open Super Admin Console ($adminUnreadCount alerts)",
                                                                            tint = semantic.goldBright,
                                                                            modifier = Modifier.padding(6.dp).size(20.dp)
                                                                        )
                                                                    }
                                                                }
                                                            }
                                                        }
                                                    },
                                                    colors = TopAppBarDefaults.topAppBarColors(
                                                        containerColor = MaterialTheme.colorScheme.surface
                                                    )
                                                )
                                                HorizontalDivider(
                                                    thickness = 0.8.dp,
                                                    color = semantic.goldBorder.copy(alpha = 0.55f)
                                                )
                                            }
                                        },
                                        bottomBar = {
                                            if (!useNavigationRail) {
                                                Column {
                                                    HorizontalDivider(
                                                        thickness = 0.6.dp,
                                                        color = semantic.cardBorder
                                                    )
                                                    NavigationBar(
                                                        windowInsets = WindowInsets.navigationBars,
                                                        containerColor = MaterialTheme.colorScheme.surface,
                                                        tonalElevation = 0.dp
                                                    ) {
                                                        tabs.forEach { (tab, label, icon) ->
                                                            NavigationBarItem(
                                                                selected = activeTab == tab,
                                                                onClick = {
                                                                    if ((role == UserRole.ADVOCATE || role == UserRole.AGENT) && tab == MainTab.WORK) {
                                                                        subScreen = ActiveSubScreen.Payments
                                                                    } else {
                                                                        activeTab = tab
                                                                    }
                                                                },
                                                                icon = { Icon(imageVector = icon, contentDescription = label) },
                                                                label = { Text(label, maxLines = 1) },
                                                                colors = NavigationBarItemDefaults.colors(
                                                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                                                    indicatorColor = semantic.goldBg
                                                                ),
                                                                modifier = Modifier.testTag("nav_${tab.name.lowercase()}")
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    ) { innerPadding ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(innerPadding)
                                        ) {
                                            if (useNavigationRail) {
                                                NavigationRail(
                                                    containerColor = MaterialTheme.colorScheme.surface
                                                ) {
                                                    Spacer(Modifier.height(12.dp))
                                                    tabs.forEach { (tab, label, icon) ->
                                                        NavigationRailItem(
                                                            selected = activeTab == tab,
                                                            onClick = {
                                                                if ((role == UserRole.ADVOCATE || role == UserRole.AGENT) && tab == MainTab.WORK) {
                                                                    subScreen = ActiveSubScreen.Payments
                                                                } else {
                                                                    activeTab = tab
                                                                }
                                                            },
                                                            icon = { Icon(imageVector = icon, contentDescription = label) },
                                                            label = { Text(label, maxLines = 1) },
                                                            modifier = Modifier.testTag("nav_${tab.name.lowercase()}")
                                                        )
                                                    }
                                                }
                                                VerticalDivider(color = semantic.cardBorder, thickness = 0.8.dp)
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .fillMaxHeight()
                                            ) {
                    when (activeTab) {
                        MainTab.HOME -> when (role) {
                            UserRole.CLIENT -> ClientHomeScreen(
                                userProfile = profile,
                                location = activeLocation,
                                nearbyAdvocatesState = nearbyAdvocatesState,
                                enquiriesState = myEnquiriesState,
                                complianceConfig = complianceConfig,
                                isAdmin = isAdmin,
                                favoriteAdvocateIds = favoriteAdvocateIds,
                                reviewsByAdvocate = publicReviewsByAdvocate,
                                onOpenLocationPicker = { showLocationPicker = true },
                                onSelectCategory = { area ->
                                    vm.updateFilters {
                                        it.copy(
                                            practiceArea = area,
                                            selectedCaseTypes = setOf(area),
                                            favoritesOnly = false
                                        )
                                    }
                                    activeTab = MainTab.DISCOVER
                                },
                                onSelectCaseTypes = { types ->
                                    vm.updateFilters {
                                        it.copy(
                                            practiceArea = types.firstOrNull(),
                                            selectedCaseTypes = types,
                                            favoritesOnly = false
                                        )
                                    }
                                    activeTab = MainTab.DISCOVER
                                },
                                onOpenDiscover = {
                                    vm.updateFilters { it.copy(favoritesOnly = false) }
                                    activeTab = MainTab.DISCOVER
                                },
                                onOpenFavorites = {
                                    vm.updateFilters { it.copy(favoritesOnly = true) }
                                    activeTab = MainTab.DISCOVER
                                },
                                onToggleFavorite = { adv ->
                                    vm.toggleFavoriteAdvocate(adv.id, adv.fullName)
                                },
                                onViewAdvocate = { subScreen = ActiveSubScreen.AdvocateDetail(it) },
                                onSubmitEnquiry = { openSubmitEnquirySafely(it) },
                                onOpenEnquiryWork = { activeTab = MainTab.WORK },
                                onOpenPayments = { subScreen = ActiveSubScreen.Payments },
                                onOpenAdminConsole = { vm.setAdminMode(true) }
                            )

                            UserRole.ADVOCATE -> AdvocateDashboardScreen(
                                myAdvocateState = myAdvocateState,
                                verificationDocs = myVerificationDocs,
                                enquiriesState = myEnquiriesState,
                                myReviews = reviewsByAdvocate[vm.currentUserId].orEmpty(),
                                diaryCounts = diaryCounts,
                                fallbackPhotoUrl = profile.photoUrl,
                                onEditProfile = { subScreen = ActiveSubScreen.EditAdvocateProfile },
                                onUpdateProfilePhoto = { vm.updateProfilePhoto(it) },
                                onUpdateAvailability = { status, hours -> vm.updateAvailability(status, hours) },
                                onUploadVerificationDoc = { title, type, fileName, ref ->
                                    vm.uploadVerificationDoc(title, type, fileName, ref)
                                },
                                onRespondEnquiry = { id, status, resp, milestone, fee ->
                                    vm.advocateRespondEnquiry(id, status, resp, milestone, fee)
                                },
                                onCreateInvoice = { enq, amt, desc -> vm.createInvoice(enq, amt, desc) },
                                onOpenChat = { enq ->
                                    vm.openChatForEnquiry(enq.id)
                                    subScreen = ActiveSubScreen.Chat(enq)
                                },
                                onOpenWorkspace = openMatterWorkspace,
                                onOpenCaseDiary = { bucket -> subScreen = ActiveSubScreen.CaseDiary(bucket) }
                            )

                            UserRole.AGENT -> AgentDashboardScreen(
                                userProfile = profile,
                                enquiriesState = myEnquiriesState,
                                complianceConfig = complianceConfig,
                                onDiscoverAdvocates = { activeTab = MainTab.DISCOVER },
                                onOpenChat = { enq ->
                                    vm.openChatForEnquiry(enq.id)
                                    subScreen = ActiveSubScreen.Chat(enq)
                                },
                                onOpenWorkspace = openMatterWorkspace,
                                onOpenWallet = { subScreen = ActiveSubScreen.Payments }
                            )
                        }

                        MainTab.DISCOVER -> DiscoverAdvocatesScreen(
                            location = activeLocation,
                            filters = searchFilters,
                            advocatesState = nearbyAdvocatesState,
                            favoriteAdvocateIds = favoriteAdvocateIds,
                            reviewsByAdvocate = publicReviewsByAdvocate,
                            onUpdateFilters = { vm.updateFilters(it) },
                            onOpenLocationPicker = { showLocationPicker = true },
                            onToggleFavorite = { adv -> vm.toggleFavoriteAdvocate(adv.id, adv.fullName) },
                            onViewAdvocate = { subScreen = ActiveSubScreen.AdvocateDetail(it) },
                            onSubmitEnquiry = { openSubmitEnquirySafely(it) }
                        )

                        MainTab.MARKET -> CaseMarketHubScreen(
                            userProfile = profile,
                            activeLocation = activeLocation,
                            complianceConfig = complianceConfig,
                            myAdvocateProfile = (myAdvocateState as? UiState.Success)?.data,
                            openRequirementsState = openCaseRequirementsState,
                            myRequirementsState = myCaseRequirementsState,
                            myBidsState = myCaseBidsState,
                            myEnquiries = (myEnquiriesState as? UiState.Success)?.data.orEmpty(),
                            selectedRequirementId = selectedRequirementId,
                            selectedRequirementBidsState = selectedRequirementBidsState,
                            requestedAdvocateSubTab = advocateMarketSubTabHint,
                            hasMoreOpenRequirements = hasMoreOpenRequirements,
                            isLoadingMoreOpenRequirements = isLoadingMoreOpenRequirements,
                            onLoadMoreOpenRequirements = { vm.loadMoreOpenCaseRequirements() },
                            onConsumeRequestedAdvocateSubTab = { vm.requestAdvocateMarketTab(null) },
                            onSelectRequirement = { vm.selectCaseRequirement(it) },
                            onPostOrUpdateRequirement = { editId, title, area, court, desc, urg, bt, minB, maxB, city, dist, st, lat, lon, sealed ->
                                vm.postOrUpdateCaseRequirement(
                                    editingRequirementId = editId,
                                    title = title,
                                    practiceArea = area,
                                    courtType = court,
                                    description = desc,
                                    urgency = urg,
                                    budgetType = bt,
                                    budgetMinInr = minB,
                                    budgetMaxInr = maxB,
                                    city = city,
                                    district = dist,
                                    state = st,
                                    latitude = lat,
                                    longitude = lon,
                                    sealAllBids = sealed
                                )
                            },
                            onUpdateRequirementStatus = { req, nextSt ->
                                vm.updateCaseRequirementStatus(req, nextSt)
                            },
                            onSubmitOrUpdateBid = { req, fee, days, summary, milestones, sealed ->
                                vm.submitOrUpdateCaseBid(req, fee, days, summary, milestones, sealed)
                            },
                            onWithdrawBid = { bid, req -> vm.withdrawCaseBid(bid, req) },
                            onShortlistBid = { bid, req, shortlist -> vm.shortlistCaseBid(bid, req, shortlist) },
                            onAwardBid = { req, bid, allBids ->
                                vm.awardCaseBid(req, bid, allBids) { createdEnqId ->
                                    vm.openMatterWorkspace(createdEnqId)
                                    subScreen = ActiveSubScreen.MatterWorkspace(createdEnqId)
                                }
                            },
                            onViewAdvocateProfile = { adv -> subScreen = ActiveSubScreen.AdvocateDetail(adv) },
                            onOpenWorkspace = { enqId ->
                                vm.openMatterWorkspace(enqId)
                                subScreen = ActiveSubScreen.MatterWorkspace(enqId)
                            },
                            onOpenVerification = {
                                val hasAdvProfile = (myAdvocateState as? UiState.Success)?.data != null
                                if (!hasAdvProfile) {
                                    subScreen = ActiveSubScreen.EditAdvocateProfile
                                } else {
                                    activeTab = MainTab.HOME
                                    vm.showMessage("Upload your Bar Council Certificate & ID in the Verification section below.")
                                }
                            },
                            onShowMessage = { vm.showMessage(it) },
                            onDeclineBid = { bid, req, note -> vm.declineCaseBid(bid, req, note) },
                            onFetchRequirementForBid = { reqId, cb -> vm.fetchRequirementForBid(reqId, cb) }
                        )

                        MainTab.WORK -> ClientWorkHubScreen(
                            enquiriesState = myEnquiriesState,
                            reviewsByEnquiry = reviewsByEnquiry,
                            onOpenChat = { enq ->
                                vm.openChatForEnquiry(enq.id)
                                subScreen = ActiveSubScreen.Chat(enq)
                            },
                            onOpenWorkspace = openMatterWorkspace,
                            onClientAdvanceStatus = { id, st -> vm.clientAdvanceEnquiry(id, st) },
                            onSubmitReview = { enq, rating, comment ->
                                vm.submitAdvocateReview(enq, rating, comment)
                            },
                            onOpenPayments = { subScreen = ActiveSubScreen.Payments }
                        )

                        MainTab.MESSAGES -> MessagesListScreen(
                            enquiriesState = myEnquiriesState,
                            currentUserId = vm.currentUserId,
                            onOpenChat = { enq ->
                                vm.openChatForEnquiry(enq.id)
                                subScreen = ActiveSubScreen.Chat(enq)
                            }
                        )

                        MainTab.PROFILE -> ProfileAndSettingsScreen(
                            userProfile = profile,
                            preferences = preferences,
                            isAdmin = isAdmin,
                            onUpdateProfile = { name, phone, city, state ->
                                vm.updateProfileSettings(name, phone, city, state)
                            },
                            onUpdateProfilePhoto = { vm.updateProfilePhoto(it) },
                            onUnblockUser = { vm.unblockUser(it) },
                            onShowToast = { vm.showMessage(it) },
                            onSwitchRole = { newRole ->
                                if (isAdmin) {
                                    vm.completeOnboardingRole(
                                        role = newRole,
                                        displayName = profile.displayName,
                                        phone = profile.phone,
                                        city = profile.city,
                                        state = profile.state
                                    )
                                    activeTab = MainTab.HOME
                                }
                            },
                            onSelectLanguage = { vm.setLanguage(it) },
                            onToggleDarkTheme = { vm.setDarkTheme(it) },
                            onOpenLocationPicker = { showLocationPicker = true },
                            onOpenSecurityCenter = { subScreen = ActiveSubScreen.SecurityCenter },
                            onOpenLegalCenter = { subScreen = ActiveSubScreen.LegalCenter() },
                            onOpenGrievanceCenter = { subScreen = ActiveSubScreen.GrievanceCenter },
                            unreadNotificationsCount = userUnreadCount,
                            onOpenNotifications = { subScreen = ActiveSubScreen.Notifications },
                            onOpenWallet = { subScreen = ActiveSubScreen.Payments },
                            onOpenUserManual = { subScreen = ActiveSubScreen.UserManual },
                            onOpenAdminConsole = { vm.setAdminMode(true) },
                            onFilePlatformComplaint = { cat, desc ->
                                vm.submitComplaint("platform", "Hire Advocate Support", cat, desc)
                            },
                            onDeleteAccount = { vm.deleteAccountData(onComplete = performSignOut) },
                            onSignOut = performSignOut
                        )
                    }
                                            }
                                        }
                                    }
                                }

                                if (showLocationPicker) {
                                    LocationPickerDialog(
                                        currentLocation = activeLocation,
                                        onLocationSelected = { vm.setLocation(it) },
                                        onDismiss = { showLocationPicker = false }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Global Payment Confirmation PIN Gate (verifies existing PIN or creates one first-time seamlessly)
        val pinAction = pendingPinAction
        if (pinAction != null) {
            PinAuthModal(
                purpose = if (preferences.hasPaymentPin) PinDialogPurpose.VERIFY_PAYMENT_PIN else PinDialogPurpose.CREATE_PAYMENT_PIN,
                actionTitle = if (preferences.hasPaymentPin) pinAction.title else "Create 4-Digit Payment PIN",
                actionSubtitle = if (preferences.hasPaymentPin) pinAction.subtitle
                else "Set a dedicated Payment PIN once to authorize Escrow funding, releases & refunds. Then your action continues automatically.",
                preferences = preferences,
                onDismiss = { pendingPinAction = null },
                onPinCreated = { record ->
                    scope.launch { preferencesManager.savePaymentPin(record) }
                    vm.logSecurityAuditEvent("PAYMENT_PIN_CREATED", "Created Payment Confirmation PIN for escrow & refund actions.")
                    val callback = pinAction.onAuthorized
                    pendingPinAction = null
                    callback()
                },
                onVerified = {
                    val callback = pinAction.onAuthorized
                    pendingPinAction = null
                    callback()
                },
                onPinFailed = { currentAttempts ->
                    scope.launch { preferencesManager.recordPinFailure(currentAttempts) }
                    vm.logSecurityAuditEvent(
                        "PAYMENT_PIN_FAILED",
                        "Incorrect Payment PIN attempt #${currentAttempts + 1}.",
                        severity = "WARNING"
                    )
                },
                onPinVerifiedReset = {
                    scope.launch { preferencesManager.resetPinFailures() }
                }
            )
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(12.dp)
        )
    }
}

@Composable
private fun SuperAdminConsoleHost(
    vm: HireAdvocateViewModel,
    context: android.content.Context,
    credentialManager: CredentialManager,
    preferences: AppPreferences,
    allReviews: List<AdvocateReview>,
    complianceConfig: PlatformComplianceConfig,
    adminUnreadCount: Int,
    liveUserProfile: UserProfile?,
    backupSchedule: BackupScheduleConfig,
    selectedDisputeEntries: List<DisputeEntry>,
    requestedAdminSection: AdminSection?,
    onConsumeRequestedSection: () -> Unit,
    onOpenLegalCenter: () -> Unit,
    onOpenAdminNotifications: () -> Unit,
    onOpenUserManual: () -> Unit,
    onRequirePaymentPin: (String, () -> Unit) -> Unit,
    onSignOutAndRelogin: () -> Unit,
    onExitAdminConsole: () -> Unit
) {
    val adminUsersState by vm.adminUsersState.collectAsStateWithLifecycle()
    val adminAdvocatesState by vm.adminAdvocatesState.collectAsStateWithLifecycle()
    val selectedAdminAdvocateDocsState by vm.selectedAdminAdvocateDocsState.collectAsStateWithLifecycle()
    val adminEnquiriesState by vm.adminEnquiriesState.collectAsStateWithLifecycle()
    val adminPaymentsState by vm.adminPaymentsState.collectAsStateWithLifecycle()
    val adminWithdrawalsState by vm.adminWithdrawalsState.collectAsStateWithLifecycle()
    val adminPayoutMethodsState by vm.adminPayoutMethodsState.collectAsStateWithLifecycle()
    val adminWalletEntriesState by vm.adminWalletEntriesState.collectAsStateWithLifecycle()
    val adminDisputesState by vm.adminDisputesState.collectAsStateWithLifecycle()
    val adminComplaintsState by vm.adminComplaintsState.collectAsStateWithLifecycle()
    val adminAuditLogsState by vm.adminAuditLogsState.collectAsStateWithLifecycle()
    val adminDbUsersCount by vm.adminDbUsersCount.collectAsStateWithLifecycle()
    val adminDbTableCounts by vm.adminDbTableCounts.collectAsStateWithLifecycle()
    val adminDbCountsLoading by vm.adminDbCountsLoading.collectAsStateWithLifecycle()
    val adminDbTruncating by vm.adminDbTruncating.collectAsStateWithLifecycle()
    val backupSnapshots by vm.backupSnapshotsState.collectAsStateWithLifecycle()
    val backupBusy by vm.backupBusy.collectAsStateWithLifecycle()
    val lastBackupExportJson by vm.lastBackupExportJson.collectAsStateWithLifecycle()
    val ledgerAuditResult by vm.ledgerAuditResult.collectAsStateWithLifecycle()
    val emailSettings by vm.emailSettingsState.collectAsStateWithLifecycle()
    val adminEmailOutboxState by vm.adminEmailOutboxState.collectAsStateWithLifecycle()
    val emailBusy by vm.emailBusy.collectAsStateWithLifecycle()
    val emailDispatchFeedback by vm.emailDispatchFeedback.collectAsStateWithLifecycle()
    val adminAllRequirementsState by vm.adminAllRequirementsState.collectAsStateWithLifecycle()
    val adminAllBidsState by vm.adminAllBidsState.collectAsStateWithLifecycle()
    val myAdminProfileState by vm.myAdminProfileState.collectAsStateWithLifecycle()
    val adminAuthSecurityState by vm.adminAuthSecurityState.collectAsStateWithLifecycle()
    val adminTeamListState by vm.adminTeamListState.collectAsStateWithLifecycle()
    val adminInvitesState by vm.adminInvitesState.collectAsStateWithLifecycle()
    val preRegisteredUsersState by vm.preRegisteredUsersState.collectAsStateWithLifecycle()
    val adminProfileBusy by vm.adminProfileBusy.collectAsStateWithLifecycle()
    val adminSecurityFeedback by vm.adminSecurityFeedback.collectAsStateWithLifecycle()
    val pendingReauthReason by vm.pendingReauthReason.collectAsStateWithLifecycle()
    val pendingReauthError by vm.pendingReauthError.collectAsStateWithLifecycle()
    val pendingEmailChangeTarget by vm.pendingEmailChangeTarget.collectAsStateWithLifecycle()
    val sessionReloginRequiredMessage by vm.sessionReloginRequiredMessage.collectAsStateWithLifecycle()

    val liveAdminDoc = (myAdminProfileState as? UiState.Success)?.data
    SuperAdminConsoleScreen(
        adminEmail = adminAuthSecurityState.authEmail.ifBlank { liveAdminDoc?.email.orEmpty().ifBlank { vm.currentUserEmail } },
        currentAdminUid = vm.currentUserId,
        adminDisplayName = liveAdminDoc?.displayName?.takeIf { it.isNotBlank() }
            ?: liveUserProfile?.displayName?.takeIf { it.isNotBlank() }
            ?: vm.currentUserDisplayName,
        usersState = adminUsersState,
        advocatesState = adminAdvocatesState,
        enquiriesState = adminEnquiriesState,
        paymentsState = adminPaymentsState,
        complaintsState = adminComplaintsState,
        auditLogsState = adminAuditLogsState,
        reviews = allReviews,
        complianceConfig = complianceConfig,
        onToggleUserStatus = { vm.adminToggleUserStatus(it) },
        onVerifyAdvocate = { adv, st, note, listed -> vm.adminVerifyAdvocate(adv, st, note, listed) },
        onToggleAdvocateListing = { adv, listed -> vm.adminToggleAdvocateListing(adv, listed) },
        selectedAdminAdvocateDocsState = selectedAdminAdvocateDocsState,
        onSelectAdminAdvocateForDocs = { vm.selectAdminAdvocateForDocs(it) },
        onReviewAdvocateDoc = { adv, doc, st, note -> vm.adminReviewVerificationDoc(adv, doc, st, note) },
        onOnboardAdvocate = { profile, linkedUid -> vm.adminOnboardAdvocate(profile, linkedUid) },
        onResolvePayment = { pay, st, note, refundAmt -> vm.adminResolvePayment(pay, st, note, refundAmt) },
        onUpdateComplaint = { id, st, note, actionTaken, officer ->
            vm.adminUpdateComplaint(id, st, note, actionTaken, officer)
        },
        onSaveCompliance = { vm.adminSaveCompliance(it) },
        onOpenLegalCenter = onOpenLegalCenter,
        adminUnreadCount = adminUnreadCount,
        onOpenAdminNotifications = onOpenAdminNotifications,
        onOpenUserManual = onOpenUserManual,
        withdrawalsState = adminWithdrawalsState,
        adminPayoutMethodsState = adminPayoutMethodsState,
        adminWalletEntriesState = adminWalletEntriesState,
        onRequirePaymentPin = onRequirePaymentPin,
        onAdminAddWalletMoney = { amount, bank, utr, note, balance ->
            vm.adminAddWalletMoney(amount, bank, utr, note, balance)
        },
        onAdminWithdrawWalletMoney = { amount, bank, utr, completeNow, note, balance ->
            vm.adminWithdrawWalletMoney(amount, bank, utr, completeNow, note, balance)
        },
        onAdminSettlePlatformFees = { amount, category, note, balance ->
            vm.adminSettlePlatformFees(amount, category, note, balance)
        },
        onAdminUpdateWalletEntryStatus = { entry, nextSt, utr, note ->
            vm.adminUpdateWalletEntryStatus(entry, nextSt, utr, note)
        },
        onAdminDeleteWalletEntry = { entry -> vm.adminDeleteWalletEntry(entry) },
        onAdminAddTreasuryBank = { h, b, acc, ifsc, type, def ->
            vm.adminAddTreasuryBank(h, b, acc, ifsc, type, def)
        },
        onAdminAddTreasuryUpi = { h, upi, def ->
            vm.adminAddTreasuryUpi(h, upi, def)
        },
        onAdminUpdateTreasuryBank = { existing, h, b, acc, ifsc, type, def ->
            vm.updateBankPayoutMethod(existing, h, b, acc, ifsc, type, def)
        },
        onAdminUpdateTreasuryUpi = { existing, h, upi, def ->
            vm.updateUpiPayoutMethod(existing, h, upi, def)
        },
        onAdminSetDefaultTreasuryMethod = { id -> vm.setDefaultPayoutMethod(id) },
        onAdminUpdateWithdrawal = { wd, nextSt, utr, note, rejReason ->
            vm.adminUpdateWithdrawal(wd, nextSt, utr, note, rejReason)
        },
        onAdminFastForwardClearing = { pay ->
            vm.adminFastForwardPaymentClearing(pay)
        },
        onAdminReviewPayoutMethod = { method, decision, reason ->
            vm.adminReviewPayoutMethod(method, decision, reason)
        },
        onAdminDeletePayoutMethod = { method ->
            vm.adminDeletePayoutMethod(method)
        },
        onAdminSetUserSuspended = { u, suspend -> vm.adminSetUserSuspended(u, suspend) },
        onAdminInsertUser = { name, email, phone, role, status, city, district, state ->
            vm.adminInsertUser(name, email, phone, role, status, city, district, state)
        },
        onAdminUpdateUser = { u, name, phone, role, status, city, district, state ->
            vm.adminUpdateUser(u, name, phone, role, status, city, district, state)
        },
        onAdminDeleteUser = { vm.adminDeleteUser(it) },
        onAdminUpdateAdvocate = { advId, advProfile ->
            vm.adminUpdateAdvocateProfile(advId, advProfile)
        },
        onAdminDeleteAdvocate = { vm.adminDeleteAdvocate(it) },
        onAdminInsertEnquiry = { client, adv, subject, area, desc, state, district, court, fee ->
            vm.adminInsertEnquiry(client, adv, subject, area, desc, state, district, court, fee)
        },
        onAdminUpdateEnquiry = { enq, subject, area, desc, state, district, court, status, fee ->
            vm.adminUpdateEnquiry(enq, subject, area, desc, state, district, court, status, fee)
        },
        onAdminDeleteEnquiry = { vm.adminDeleteEnquiry(it) },
        onAdminInsertPayment = { enq, baseAmt, desc, gst18, status ->
            vm.adminInsertPayment(enq, baseAmt, desc, gst18, status)
        },
        onAdminUpdatePayment = { pay, desc, baseAmt, gst18, status, ref, note ->
            vm.adminUpdatePayment(pay, desc, baseAmt, gst18, status, ref, note)
        },
        onAdminDeletePayment = { vm.adminDeletePayment(it) },
        onAdminDeleteWithdrawal = { vm.adminDeleteWithdrawal(it) },
        onAdminDeleteComplaint = { vm.adminDeleteComplaint(it) },
        onAdminDeleteReview = { vm.adminDeleteReview(it) },
        adminDbUsersCount = adminDbUsersCount,
        adminDbTableCounts = adminDbTableCounts,
        adminDbCountsLoading = adminDbCountsLoading,
        adminDbTruncating = adminDbTruncating,
        onRefreshAdminTableCounts = { vm.refreshAdminTableCounts() },
        onTruncateSelectedTables = { vm.adminTruncateSelectedTables(context, it) },
        backupSchedule = backupSchedule,
        backupSnapshots = backupSnapshots,
        backupBusy = backupBusy,
        lastBackupExportJson = lastBackupExportJson,
        ledgerAuditResult = ledgerAuditResult,
        onRunLedgerIntegrityAudit = { vm.runFullLedgerIntegrityAudit() },
        onCreateBackup = { tables, label, type, saveLocal, passphrase, retention, onReady ->
            vm.adminCreateBackup(context, tables, label, type, saveLocal, passphrase, retention, onReady)
        },
        onSaveBackupSchedule = { vm.adminSaveBackupSchedule(it) },
        onVerifyBackupSnapshot = { snap, rawJson, pass ->
            vm.adminVerifyBackupSnapshot(snap, rawJson, pass)
        },
        onRestoreBackupJson = { json, pass, tables, snapId ->
            vm.adminRestoreFromBackupJson(json, pass, tables, snapId)
        },
        onDeleteBackupSnapshot = { vm.adminDeleteBackupSnapshot(it) },
        disputesState = adminDisputesState,
        selectedDisputeEntries = selectedDisputeEntries,
        onSelectDispute = { vm.selectDispute(it) },
        onAdminIssueDisputeDetermination = { disp, pay, refAmt, note, hold ->
            vm.adminIssueDisputeDetermination(disp, pay, refAmt, note, hold)
        },
        onAdminToggleDisputeChargebackHold = { disp, hold, note ->
            vm.adminToggleDisputeChargebackHold(disp, hold, note)
        },
        emailSettings = emailSettings,
        directEmailConfig = preferences.directEmailConfig,
        emailOutboxState = adminEmailOutboxState,
        emailBusy = emailBusy,
        emailDispatchFeedback = emailDispatchFeedback,
        onClearEmailFeedback = { vm.clearEmailDispatchFeedback() },
        onSaveEmailSettings = { vm.adminSaveEmailSettings(it) },
        onSaveDirectEmailConfig = { cfg, sec, clr -> vm.adminSaveDirectEmailConfig(cfg, sec, clr) },
        onTestDirectEmailConnection = { cfg, sec -> vm.adminTestDirectEmailConnection(cfg, sec) },
        onSendTestEmail = { to, name, ev, bypass -> vm.adminSendTestEmail(to, name, ev, bypass) },
        onComposeAndSendEmail = { to, name, rUid, role, subj, body, cat, ref, qOnly, onDone ->
            vm.adminComposeAndSendEmail(to, name, rUid, role, subj, body, cat, ref, qOnly, onDone)
        },
        onDispatchOutboxRecord = { rec, override -> vm.adminDispatchOutboxRecord(rec, override) },
        onDispatchPendingQueue = { vm.adminDispatchPendingQueue() },
        onUpdateEmailRecord = { rec, st, email, mode, err ->
            vm.adminUpdateEmailRecord(rec, st, email, mode, err)
        },
        onDeleteEmailRecord = { vm.adminDeleteEmailRecord(it) },
        caseRequirementsState = adminAllRequirementsState,
        caseBidsState = adminAllBidsState,
        onAdminModerateRequirement = { req, st, reason ->
            vm.adminModerateCaseRequirement(req, st, reason)
        },
        onAdminDeleteRequirement = { req ->
            vm.adminDeleteCaseRequirement(req)
        },
        myAdminProfileState = myAdminProfileState,
        currentUserProfile = liveUserProfile,
        adminAuthSecurityState = adminAuthSecurityState,
        adminTeamListState = adminTeamListState,
        adminInvitesState = adminInvitesState,
        preRegisteredUsersState = preRegisteredUsersState,
        adminProfileBusy = adminProfileBusy,
        adminSecurityFeedback = adminSecurityFeedback,
        pendingReauthReason = pendingReauthReason,
        pendingReauthError = pendingReauthError,
        pendingEmailChangeTarget = pendingEmailChangeTarget,
        sessionReloginRequiredMessage = sessionReloginRequiredMessage,
        onClearAdminSecurityFeedback = { vm.clearAdminSecurityFeedback() },
        onSaveAdminProfile = { displayName, phone, designation, bio, alertEmail, city, district, state, photoUrl, preferredLanguage ->
            vm.saveAdminProfile(displayName, phone, designation, bio, alertEmail, city, district, state, photoUrl, preferredLanguage)
        },
        onRefreshAdminAuthSecurity = { syncEmail -> vm.refreshAdminAuthSecurity(syncEmail) },
        onSendCurrentAdminEmailVerification = { vm.sendCurrentAdminEmailVerification() },
        onClearPendingEmailChange = { vm.clearPendingEmailChangeTarget() },
        onSignOutAndRelogin = onSignOutAndRelogin,
        onRequestAdminLoginEmailChange = { newEmail, currentPassword, onSuccess ->
            vm.requestAdminLoginEmailChange(newEmail, currentPassword, onSuccess)
        },
        onLinkAdminPasswordCredential = { newPassword, onSuccess ->
            vm.linkAdminPasswordCredential(newPassword, onSuccess)
        },
        onChangeAdminPassword = { currentPassword, newPassword, onSuccess ->
            vm.changeAdminPassword(currentPassword, newPassword, onSuccess)
        },
        onSendAdminPasswordReset = { targetEmail ->
            vm.sendAdminPasswordReset(targetEmail)
        },
        onClearPendingReauthError = { vm.clearPendingReauthError() },
        onReauthenticateAdminWithPassword = { pass ->
            vm.reauthenticateAdminWithPassword(pass)
        },
        onReauthenticateAdminWithGoogle = {
            vm.reauthenticateAdminWithGoogle(context, credentialManager)
        },
        onDismissAdminReauthPrompt = { vm.dismissAdminReauthPrompt() },
        onAdminCreateUserOrAdmin = { displayName, email, phone, role, accountStatus, designation, city, district, state, preferredLanguage, onboardingMode, tempPass, onSuccessNotice, onErrorNotice ->
            vm.adminCreateUserOrAdmin(
                context = context,
                displayName = displayName,
                email = email,
                phone = phone,
                role = role,
                accountStatus = accountStatus,
                designation = designation,
                city = city,
                district = district,
                state = state,
                preferredLanguage = preferredLanguage,
                onboardingMode = onboardingMode,
                temporaryPassword = tempPass,
                onSuccessNotice = onSuccessNotice,
                onErrorNotice = onErrorNotice
            )
        },
        onAdminPromoteUserToAdmin = { targetUser ->
            vm.adminPromoteUserToAdmin(targetUser)
        },
        onAdminRevokeAdminAccess = { adminDoc, fallbackRole ->
            vm.adminRevokeAdminAccess(adminDoc, fallbackRole)
        },
        onAdminRevokeInvite = { inv ->
            vm.adminRevokeInvite(inv)
        },
        onAdminCancelPreRegistration = { pre ->
            vm.adminCancelPreRegistration(pre)
        },
        requestedSection = requestedAdminSection,
        onConsumeRequestedSection = onConsumeRequestedSection,
        onShowMessage = { vm.showMessage(it) },
        onExitAdminConsole = onExitAdminConsole
    )
}
