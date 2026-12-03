package com.example.ui.screens

import android.Manifest
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.auth.GoogleSignInButton
import com.example.core.IndiaLegalDirectoryData
import com.example.core.LocationHelper
import com.example.data.AdvocateProfile
import com.example.ui.components.BciComplianceBanner
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.NavyDark
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.VerifiedGreen
import com.example.ui.theme.VerifiedGreenBg
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.launch

/**
 * Holds manually filled registration details across the Google Sign-In handoff
 * so users never re-enter information after authenticating.
 */
sealed interface PendingManualRegistration {
    val preferredLanguage: String

    data class Client(
        val displayName: String,
        val phone: String?,
        val city: String,
        val district: String,
        val state: String,
        override val preferredLanguage: String
    ) : PendingManualRegistration

    data class Advocate(
        val displayName: String,
        val phone: String?,
        val advocateProfile: AdvocateProfile,
        override val preferredLanguage: String
    ) : PendingManualRegistration

    data class Agent(
        val displayName: String,
        val phone: String?,
        val city: String,
        val district: String,
        val state: String,
        val agencyName: String,
        val agentLicenseNote: String,
        override val preferredLanguage: String
    ) : PendingManualRegistration
}

// ==================== 1. DEDICATED USER / CLIENT REGISTRATION PAGE ====================

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ClientRegistrationScreen(
    isAuthenticated: Boolean,
    defaultName: String,
    authenticatedEmail: String?,
    selectedLanguage: String,
    isSubmitting: Boolean = false,
    onBack: () -> Unit,
    onAuthenticatedSubmit: (PendingManualRegistration.Client) -> Unit,
    onGoogleAuthAndRegister: (FirebaseUser, PendingManualRegistration.Client) -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var fullName by remember(defaultName) { mutableStateOf(defaultName) }
    var phone by remember { mutableStateOf("") }
    var city by remember { mutableStateOf("Surat") }
    var district by remember { mutableStateOf("Surat") }
    var state by remember { mutableStateOf("Gujarat") }
    var languageCode by remember(selectedLanguage) { mutableStateOf(selectedLanguage) }
    var consentChecked by remember { mutableStateOf(true) }
    var gpsStatus by remember { mutableStateOf<String?>(null) }
    var authError by remember { mutableStateOf<String?>(null) }

    val gpsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        if (perms[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            perms[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        ) {
            scope.launch {
                LocationHelper.fetchCurrentGpsLocation(context)
                    .onSuccess { loc ->
                        if (loc.city.isNotBlank()) city = loc.city
                        if (loc.district.isNotBlank()) district = loc.district
                        if (loc.state.isNotBlank()) state = loc.state
                        gpsStatus = "Detected location: ${loc.city}, ${loc.state}"
                    }
                    .onFailure { gpsStatus = it.localizedMessage }
            }
        } else {
            gpsStatus = "Location permission denied; pick a city below or enter manually."
        }
    }

    val isFormValid = fullName.trim().length >= 2 &&
        city.trim().length >= 2 &&
        state.trim().length >= 2 &&
        consentChecked

    fun buildRegistration(): PendingManualRegistration.Client = PendingManualRegistration.Client(
        displayName = fullName.trim(),
        phone = phone.trim().takeIf { it.isNotBlank() },
        city = city.trim(),
        district = district.trim().ifBlank { city.trim() },
        state = state.trim(),
        preferredLanguage = languageCode
    )

    RegistrationPageShell(
        title = "User / Client Registration",
        headerTitle = "Register as a Client",
        headerSubtitle = "Find nearby verified advocates, submit confidential legal enquiries, and track every stage transparently.",
        headerIcon = Icons.Filled.Person,
        authenticatedEmail = authenticatedEmail,
        onBack = onBack
    ) {
        RegistrationSectionLabel("Personal Details")
        OutlinedTextField(
            value = fullName,
            onValueChange = { fullName = it },
            label = { Text("Full Name *") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("client_reg_name_input")
        )
        OutlinedTextField(
            value = phone,
            onValueChange = { phone = it },
            label = { Text("Mobile Number (e.g. +91 9876543210)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("client_reg_phone_input")
        )

        RegistrationSectionLabel("Preferred Language")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("EN" to "English", "GU" to "ગુજરાતી", "HI" to "हिन्दी").forEach { (code, label) ->
                FilterChip(
                    selected = languageCode == code,
                    onClick = { languageCode = code },
                    label = { Text(label) }
                )
            }
        }

        RegistrationSectionLabel("Location for Nearby Advocates")
        OutlinedButton(
            onClick = {
                gpsLauncher.launch(
                    arrayOf(
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                    )
                )
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Filled.MyLocation, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Use Current GPS Location")
        }
        if (gpsStatus != null) {
            Text(gpsStatus!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            IndiaLegalDirectoryData.majorCities.take(7).forEach { preset ->
                FilterChip(
                    selected = city.equals(preset.city, ignoreCase = true),
                    onClick = {
                        city = preset.city
                        district = preset.district
                        state = preset.state
                    },
                    label = { Text(preset.city) }
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = city,
                onValueChange = { city = it },
                label = { Text("City *") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = district,
                onValueChange = { district = it },
                label = { Text("District *") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }
        OutlinedTextField(
            value = state,
            onValueChange = { state = it },
            label = { Text("State *") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        RegistrationConsentRow(
            checked = consentChecked,
            text = "I accept the Terms, India DPDP Privacy Policy, and BCI Rule 36 disclosure (neutral directory with no solicitation).",
            tag = "client_reg_consent_checkbox",
            onToggle = { consentChecked = it }
        )

        RegistrationSubmitFooter(
            isAuthenticated = isAuthenticated,
            isFormValid = isFormValid,
            isSubmitting = isSubmitting,
            authenticatedLabel = "Complete User Registration",
            googleLabel = "Verify with Google & Register User",
            submitTag = "client_reg_submit_button",
            authError = authError,
            onAuthenticatedClick = { onAuthenticatedSubmit(buildRegistration()) },
            onGoogleAuthSuccess = { user ->
                authError = null
                onGoogleAuthAndRegister(user, buildRegistration())
            },
            onGoogleAuthError = { authError = it }
        )
    }
}

// ==================== 2. DEDICATED ADVOCATE REGISTRATION PAGE ====================

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AdvocateRegistrationScreen(
    isAuthenticated: Boolean,
    defaultName: String,
    authenticatedEmail: String?,
    selectedLanguage: String,
    isSubmitting: Boolean = false,
    onBack: () -> Unit,
    onAuthenticatedSubmit: (PendingManualRegistration.Advocate) -> Unit,
    onGoogleAuthAndRegister: (FirebaseUser, PendingManualRegistration.Advocate) -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val initialName = remember(defaultName) {
        when {
            defaultName.isBlank() -> ""
            defaultName.startsWith("Adv.", ignoreCase = true) -> defaultName
            else -> "Adv. $defaultName"
        }
    }

    var fullName by remember(initialName) { mutableStateOf(initialName) }
    var phone by remember { mutableStateOf("") }
    var enrollmentNumber by remember { mutableStateOf("G/") }
    var enrollmentDate by remember { mutableStateOf("2018-08-15") }
    var stateBarCouncil by remember { mutableStateOf("Bar Council of Gujarat") }
    var barAssociation by remember { mutableStateOf("Surat District Bar Association") }
    var qualifications by remember { mutableStateOf("B.A. LL.B., LL.M.") }
    var yearsStr by remember { mutableStateOf("5") }
    var officeAddress by remember { mutableStateOf("") }
    var chamberAddress by remember { mutableStateOf("") }
    var city by remember { mutableStateOf("Surat") }
    var district by remember { mutableStateOf("Surat") }
    var state by remember { mutableStateOf("Gujarat") }
    var pinCode by remember { mutableStateOf("395001") }
    var lat by remember { mutableStateOf(21.1702) }
    var lng by remember { mutableStateOf(72.8311) }
    var workingHours by remember { mutableStateOf("Mon-Sat, 10:00 AM - 6:30 PM") }
    var bio by remember { mutableStateOf("") }
    var listedPublicly by remember { mutableStateOf(true) }
    var languageCode by remember(selectedLanguage) { mutableStateOf(selectedLanguage) }
    var consentChecked by remember { mutableStateOf(true) }
    var gpsStatus by remember { mutableStateOf<String?>(null) }
    var authError by remember { mutableStateOf<String?>(null) }

    val selectedAreas = remember { mutableStateListOf("Civil", "Property") }
    val selectedCourts = remember { mutableStateListOf("Surat District & Sessions Court") }
    val selectedLanguages = remember { mutableStateListOf("English", "Gujarati", "Hindi") }

    val gpsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        if (perms[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            perms[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        ) {
            scope.launch {
                LocationHelper.fetchCurrentGpsLocation(context)
                    .onSuccess { loc ->
                        lat = loc.latitude
                        lng = loc.longitude
                        if (loc.city.isNotBlank()) city = loc.city
                        if (loc.district.isNotBlank()) district = loc.district
                        if (loc.state.isNotBlank()) state = loc.state
                        if (loc.pinCode.isNotBlank()) pinCode = loc.pinCode
                        gpsStatus = "Captured Office GPS: ${String.format(java.util.Locale.US, "%.4f, %.4f", lat, lng)}"
                    }
                    .onFailure { gpsStatus = it.localizedMessage }
            }
        } else {
            gpsStatus = "Location permission denied; choose a city preset below to set coordinates."
        }
    }

    val isFormValid = fullName.trim().length >= 2 &&
        enrollmentNumber.trim().length >= 3 &&
        enrollmentDate.trim().length >= 4 &&
        stateBarCouncil.trim().length >= 3 &&
        qualifications.trim().length >= 2 &&
        officeAddress.trim().length >= 4 &&
        city.trim().length >= 2 &&
        state.trim().length >= 2 &&
        pinCode.trim().length >= 4 &&
        consentChecked

    fun buildRegistration(): PendingManualRegistration.Advocate {
        val advProfile = AdvocateProfile(
            fullName = fullName.trim(),
            enrollmentNumber = enrollmentNumber.trim(),
            enrollmentDate = enrollmentDate.trim(),
            stateBarCouncil = stateBarCouncil.trim(),
            barAssociation = barAssociation.trim().takeIf { it.isNotBlank() },
            qualifications = qualifications.trim(),
            practiceAreas = selectedAreas.toList(),
            courts = selectedCourts.toList(),
            languages = selectedLanguages.toList(),
            officeAddress = officeAddress.trim(),
            chamberAddress = chamberAddress.trim().takeIf { it.isNotBlank() },
            city = city.trim(),
            district = district.trim().ifBlank { city.trim() },
            state = state.trim(),
            pinCode = pinCode.trim().ifBlank { "395001" },
            latitude = lat,
            longitude = lng,
            workingLocations = listOf(city.trim(), district.trim().ifBlank { city.trim() }).distinct(),
            availabilityStatus = "AVAILABLE",
            workingHours = workingHours.trim().takeIf { it.isNotBlank() },
            professionalContact = phone.trim().takeIf { it.isNotBlank() },
            yearsOfPractice = yearsStr.toLongOrNull() ?: 0L,
            bioSummary = bio.trim().takeIf { it.isNotBlank() },
            verificationStatus = "PENDING",
            listedPublicly = listedPublicly
        )
        return PendingManualRegistration.Advocate(
            displayName = fullName.trim(),
            phone = phone.trim().takeIf { it.isNotBlank() },
            advocateProfile = advProfile,
            preferredLanguage = languageCode
        )
    }

    RegistrationPageShell(
        title = "Advocate Registration",
        headerTitle = "Register as an Advocate",
        headerSubtitle = "Enter your Bar Council enrollment, practice areas, and office coordinates for directory listing & Super Admin verification.",
        headerIcon = Icons.Filled.Gavel,
        authenticatedEmail = authenticatedEmail,
        onBack = onBack
    ) {
        RegistrationSectionLabel("Bar Council & Professional Particulars")
        OutlinedTextField(
            value = fullName,
            onValueChange = { fullName = it },
            label = { Text("Advocate Full Name * (e.g. Adv. Rajesh Patel)") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("advocate_reg_name_input")
        )
        OutlinedTextField(
            value = phone,
            onValueChange = { phone = it },
            label = { Text("Official Professional Phone (e.g. +91 9876543210)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("advocate_reg_phone_input")
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = enrollmentNumber,
                onValueChange = { enrollmentNumber = it },
                label = { Text("Bar Enrollment No *") },
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .testTag("advocate_reg_enrollment_input")
            )
            OutlinedTextField(
                value = enrollmentDate,
                onValueChange = { enrollmentDate = it },
                label = { Text("Enrollment Date *") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }
        OutlinedTextField(
            value = stateBarCouncil,
            onValueChange = { stateBarCouncil = it },
            label = { Text("State Bar Council *") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = barAssociation,
            onValueChange = { barAssociation = it },
            label = { Text("Bar Association Membership") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = qualifications,
                onValueChange = { qualifications = it },
                label = { Text("Academic Qualifications *") },
                singleLine = true,
                modifier = Modifier.weight(1.4f)
            )
            OutlinedTextField(
                value = yearsStr,
                onValueChange = { yearsStr = it.filter { ch -> ch.isDigit() } },
                label = { Text("Years") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(0.6f)
            )
        }

        RegistrationSectionLabel("Areas of Practice *")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            IndiaLegalDirectoryData.practiceAreas.forEach { area ->
                val checked = area in selectedAreas
                FilterChip(
                    selected = checked,
                    onClick = {
                        if (checked && selectedAreas.size > 1) selectedAreas.remove(area)
                        else if (!checked) selectedAreas.add(area)
                    },
                    label = { Text(area) }
                )
            }
        }

        RegistrationSectionLabel("Court Jurisdictions *")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            IndiaLegalDirectoryData.courts.take(8).forEach { court ->
                val checked = court in selectedCourts
                FilterChip(
                    selected = checked,
                    onClick = {
                        if (checked && selectedCourts.size > 1) selectedCourts.remove(court)
                        else if (!checked) selectedCourts.add(court)
                    },
                    label = { Text(court, style = MaterialTheme.typography.labelSmall) }
                )
            }
        }

        RegistrationSectionLabel("Languages Known *")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            IndiaLegalDirectoryData.languages.take(6).forEach { lang ->
                val checked = lang in selectedLanguages
                FilterChip(
                    selected = checked,
                    onClick = {
                        if (checked && selectedLanguages.size > 1) selectedLanguages.remove(lang)
                        else if (!checked) selectedLanguages.add(lang)
                    },
                    label = { Text(lang) }
                )
            }
        }

        RegistrationSectionLabel("Office / Chamber Location & GPS Coordinates")
        OutlinedButton(
            onClick = {
                gpsLauncher.launch(
                    arrayOf(
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                    )
                )
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Filled.MyLocation, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Capture Office GPS Coordinates")
        }
        if (gpsStatus != null) {
            Text(gpsStatus!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            IndiaLegalDirectoryData.majorCities.take(7).forEach { preset ->
                FilterChip(
                    selected = city.equals(preset.city, ignoreCase = true),
                    onClick = {
                        city = preset.city
                        district = preset.district
                        state = preset.state
                        pinCode = preset.pinCode
                        lat = preset.latitude
                        lng = preset.longitude
                    },
                    label = { Text(preset.city) }
                )
            }
        }

        OutlinedTextField(
            value = officeAddress,
            onValueChange = { officeAddress = it },
            label = { Text("Office Address * (min 4 chars, never private home)") },
            minLines = 2,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("advocate_reg_office_address_input")
        )
        OutlinedTextField(
            value = chamberAddress,
            onValueChange = { chamberAddress = it },
            label = { Text("Court Chamber Address (Optional)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = city,
                onValueChange = { city = it },
                label = { Text("City *") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = pinCode,
                onValueChange = { pinCode = it },
                label = { Text("PIN *") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(0.8f)
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = district,
                onValueChange = { district = it },
                label = { Text("District *") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = state,
                onValueChange = { state = it },
                label = { Text("State *") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }
        OutlinedTextField(
            value = workingHours,
            onValueChange = { workingHours = it },
            label = { Text("Chamber / Working Hours") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = bio,
            onValueChange = { bio = it },
            label = { Text("Factual Practice Summary (BCI Rule 36 Compliant)") },
            minLines = 2,
            modifier = Modifier.fillMaxWidth()
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("List in Public Nearby Directory", style = MaterialTheme.typography.bodyMedium)
            Switch(checked = listedPublicly, onCheckedChange = { listedPublicly = it })
        }

        RegistrationConsentRow(
            checked = consentChecked,
            text = "I declare that my Bar Council enrollment details are accurate, contain no promotional claims, and comply with Bar Council of India Rule 36.",
            tag = "advocate_reg_consent_checkbox",
            onToggle = { consentChecked = it }
        )

        RegistrationSubmitFooter(
            isAuthenticated = isAuthenticated,
            isFormValid = isFormValid,
            isSubmitting = isSubmitting,
            authenticatedLabel = "Complete Advocate Registration",
            googleLabel = "Verify with Google & Register Advocate",
            submitTag = "advocate_reg_submit_button",
            authError = authError,
            onAuthenticatedClick = { onAuthenticatedSubmit(buildRegistration()) },
            onGoogleAuthSuccess = { user ->
                authError = null
                onGoogleAuthAndRegister(user, buildRegistration())
            },
            onGoogleAuthError = { authError = it }
        )
    }
}

// ==================== 3. DEDICATED AGENT REGISTRATION PAGE ====================

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AgentRegistrationScreen(
    isAuthenticated: Boolean,
    defaultName: String,
    authenticatedEmail: String?,
    selectedLanguage: String,
    isSubmitting: Boolean = false,
    onBack: () -> Unit,
    onAuthenticatedSubmit: (PendingManualRegistration.Agent) -> Unit,
    onGoogleAuthAndRegister: (FirebaseUser, PendingManualRegistration.Agent) -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var fullName by remember(defaultName) { mutableStateOf(defaultName) }
    var phone by remember { mutableStateOf("") }
    var agencyName by remember { mutableStateOf("") }
    var city by remember { mutableStateOf("Surat") }
    var district by remember { mutableStateOf("Surat") }
    var state by remember { mutableStateOf("Gujarat") }
    var agentNote by remember {
        mutableStateOf("Authorized client coordinator assisting clients in submitting legal enquiries — strictly compliant with BCI Rule 36 (zero commission / no fee-sharing).")
    }
    var languageCode by remember(selectedLanguage) { mutableStateOf(selectedLanguage) }
    var consentChecked by remember { mutableStateOf(true) }
    var gpsStatus by remember { mutableStateOf<String?>(null) }
    var authError by remember { mutableStateOf<String?>(null) }

    val gpsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        if (perms[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            perms[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        ) {
            scope.launch {
                LocationHelper.fetchCurrentGpsLocation(context)
                    .onSuccess { loc ->
                        if (loc.city.isNotBlank()) city = loc.city
                        if (loc.district.isNotBlank()) district = loc.district
                        if (loc.state.isNotBlank()) state = loc.state
                        gpsStatus = "Detected location: ${loc.city}, ${loc.state}"
                    }
                    .onFailure { gpsStatus = it.localizedMessage }
            }
        } else {
            gpsStatus = "Location permission denied; pick a city below or enter manually."
        }
    }

    val isFormValid = fullName.trim().length >= 2 &&
        agencyName.trim().length >= 2 &&
        city.trim().length >= 2 &&
        state.trim().length >= 2 &&
        agentNote.trim().length >= 10 &&
        consentChecked

    fun buildRegistration(): PendingManualRegistration.Agent = PendingManualRegistration.Agent(
        displayName = fullName.trim(),
        phone = phone.trim().takeIf { it.isNotBlank() },
        city = city.trim(),
        district = district.trim().ifBlank { city.trim() },
        state = state.trim(),
        agencyName = agencyName.trim(),
        agentLicenseNote = agentNote.trim(),
        preferredLanguage = languageCode
    )

    RegistrationPageShell(
        title = "Agent Registration",
        headerTitle = "Register as an Authorized Agent",
        headerSubtitle = "Coordinate legal enquiries on behalf of authorized clients with transparent non-commission BCI Rule 36 compliance.",
        headerIcon = Icons.Filled.Badge,
        authenticatedEmail = authenticatedEmail,
        onBack = onBack
    ) {
        RegistrationSectionLabel("Agent & Organization Details")
        OutlinedTextField(
            value = fullName,
            onValueChange = { fullName = it },
            label = { Text("Agent Full Name *") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("agent_reg_name_input")
        )
        OutlinedTextField(
            value = phone,
            onValueChange = { phone = it },
            label = { Text("Mobile Number (e.g. +91 9876543210)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("agent_reg_phone_input")
        )
        OutlinedTextField(
            value = agencyName,
            onValueChange = { agencyName = it },
            label = { Text("Authorized Agency / Legal Aid Organization Name *") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("agent_reg_agency_input")
        )

        RegistrationSectionLabel("Operating Location")
        OutlinedButton(
            onClick = {
                gpsLauncher.launch(
                    arrayOf(
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                    )
                )
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Filled.MyLocation, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Use Current GPS Location")
        }
        if (gpsStatus != null) {
            Text(gpsStatus!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            IndiaLegalDirectoryData.majorCities.take(7).forEach { preset ->
                FilterChip(
                    selected = city.equals(preset.city, ignoreCase = true),
                    onClick = {
                        city = preset.city
                        district = preset.district
                        state = preset.state
                    },
                    label = { Text(preset.city) }
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = city,
                onValueChange = { city = it },
                label = { Text("City *") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = district,
                onValueChange = { district = it },
                label = { Text("District *") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }
        OutlinedTextField(
            value = state,
            onValueChange = { state = it },
            label = { Text("State *") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        RegistrationSectionLabel("Preferred Language")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("EN" to "English", "GU" to "ગુજરાતી", "HI" to "हिन्दी").forEach { (code, label) ->
                FilterChip(
                    selected = languageCode == code,
                    onClick = { languageCode = code },
                    label = { Text(label) }
                )
            }
        }

        RegistrationSectionLabel("BCI Rule 36 Non-Commission Declaration")
        OutlinedTextField(
            value = agentNote,
            onValueChange = { agentNote = it },
            label = { Text("Authorization & Compliance Declaration *") },
            minLines = 3,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("agent_reg_note_input")
        )

        RegistrationConsentRow(
            checked = consentChecked,
            text = "I confirm I act only on explicit client authorization, receive zero commission or fee-sharing from advocates, and comply with BCI Rule 36 & DPDP Act.",
            tag = "agent_reg_consent_checkbox",
            onToggle = { consentChecked = it }
        )

        RegistrationSubmitFooter(
            isAuthenticated = isAuthenticated,
            isFormValid = isFormValid,
            isSubmitting = isSubmitting,
            authenticatedLabel = "Complete Agent Registration",
            googleLabel = "Verify with Google & Register Agent",
            submitTag = "agent_reg_submit_button",
            authError = authError,
            onAuthenticatedClick = { onAuthenticatedSubmit(buildRegistration()) },
            onGoogleAuthSuccess = { user ->
                authError = null
                onGoogleAuthAndRegister(user, buildRegistration())
            },
            onGoogleAuthError = { authError = it }
        )
    }
}

// ==================== SHARED REGISTRATION UI SHELL ====================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RegistrationPageShell(
    title: String,
    headerTitle: String,
    headerSubtitle: String,
    headerIcon: ImageVector,
    authenticatedEmail: String?,
    onBack: () -> Unit,
    content: @Composable () -> Unit
) {
    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = { Text(title) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("registration_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = NavyPrimary)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Brush.linearGradient(listOf(NavyPrimary, NavyDark)))
                            .padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = Color.White.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(
                                imageVector = headerIcon,
                                contentDescription = null,
                                tint = GoldAccent,
                                modifier = Modifier
                                    .padding(12.dp)
                                    .size(28.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = headerTitle,
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = headerSubtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                        }
                    }
                }

                if (!authenticatedEmail.isNullOrBlank()) {
                    Surface(
                        color = VerifiedGreenBg,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, VerifiedGreen.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = null,
                                tint = VerifiedGreen,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Google account verified: $authenticatedEmail",
                                style = MaterialTheme.typography.labelMedium,
                                color = VerifiedGreen
                            )
                        }
                    }
                }

                content()
                BciComplianceBanner()
                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }
}

@Composable
private fun RegistrationSectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(top = 4.dp)
    )
}

@Composable
private fun RegistrationConsentRow(
    checked: Boolean,
    text: String,
    tag: String,
    onToggle: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onToggle(!checked) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = onToggle,
            modifier = Modifier.testTag(tag)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun RegistrationSubmitFooter(
    isAuthenticated: Boolean,
    isFormValid: Boolean,
    isSubmitting: Boolean,
    authenticatedLabel: String,
    googleLabel: String,
    submitTag: String,
    authError: String?,
    onAuthenticatedClick: () -> Unit,
    onGoogleAuthSuccess: (FirebaseUser) -> Unit,
    onGoogleAuthError: (String) -> Unit
) {
    if (!isFormValid) {
        Text(
            text = "Please complete all required (*) fields and accept the compliance declaration to continue.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }

    if (isAuthenticated) {
        Button(
            onClick = onAuthenticatedClick,
            enabled = isFormValid && !isSubmitting,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .testTag(submitTag)
        ) {
            if (isSubmitting) {
                CircularProgressIndicator(
                    modifier = Modifier.size(22.dp),
                    color = MaterialTheme.colorScheme.onPrimary,
                    strokeWidth = 2.dp
                )
            } else {
                Text(authenticatedLabel, style = MaterialTheme.typography.labelLarge)
            }
        }
    } else {
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "Final step: Tap below to verify your identity with Google Sign-In. Your manually filled details above will be saved to your account automatically.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(12.dp)
            )
        }
        GoogleSignInButton(
            label = googleLabel,
            enabled = isFormValid && !isSubmitting,
            onAuthSuccess = onGoogleAuthSuccess,
            onAuthError = onGoogleAuthError,
            modifier = Modifier.testTag(submitTag)
        )
    }

    AnimatedVisibility(visible = authError != null, enter = fadeIn()) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.errorContainer,
            shape = RoundedCornerShape(10.dp)
        ) {
            Text(
                text = authError.orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.padding(12.dp)
            )
        }
    }
}
