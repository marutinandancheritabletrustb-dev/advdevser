package com.example

import com.example.auth.EmailActionMode
import com.example.auth.FIREBASE_AUTH_HOST_PRIMARY
import com.example.auth.FIREBASE_AUTH_HOST_SECONDARY
import com.example.auth.PasswordStrengthLevel
import com.example.auth.evaluatePasswordStrength
import com.example.auth.friendlyActionCodeFailureMessage
import com.example.auth.isActionCodeExpiredOrUsedError
import com.example.auth.isActionCodeExpiredOrUsedThrowable
import com.example.auth.isTrustedFirebaseActionUrl
import com.example.auth.parseFirebaseEmailActionLink
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

class EmailActionLinkHelperTest {

    @Test
    fun parseDirectResetPasswordLink_firebaseappHost() {
        val url = "https://$FIREBASE_AUTH_HOST_PRIMARY/__/auth/action?mode=resetPassword&oobCode=ABC123xyz_7890&apiKey=testKey&lang=en"
        val parsed = parseFirebaseEmailActionLink(url)

        assertNotNull(parsed)
        assertEquals(EmailActionMode.RESET_PASSWORD, parsed!!.mode)
        assertEquals("ABC123xyz_7890", parsed.oobCode)
        assertEquals("testKey", parsed.apiKey)
        assertEquals("en", parsed.lang)
        assertFalse(parsed.isRawCode)
        assertTrue(isTrustedFirebaseActionUrl(url))
    }

    @Test
    fun parseDirectVerifyAndChangeEmailLink_webAppHost() {
        val url = "https://$FIREBASE_AUTH_HOST_SECONDARY/__/auth/action?mode=verifyAndChangeEmail&oobCode=CHANGE_CODE_987654&continueUrl=https%3A%2F%2Fexample.com"
        val parsed = parseFirebaseEmailActionLink(url)

        assertNotNull(parsed)
        assertEquals(EmailActionMode.VERIFY_AND_CHANGE_EMAIL, parsed!!.mode)
        assertEquals("CHANGE_CODE_987654", parsed.oobCode)
        assertEquals("https://example.com", parsed.continueUrl)
        assertTrue(isTrustedFirebaseActionUrl(url))
    }

    @Test
    fun parseGmailRedirectWrapper_unwrapsSuccessfully() {
        val inner = "https://$FIREBASE_AUTH_HOST_PRIMARY/__/auth/action?mode=verifyEmail&oobCode=VERIFY_CODE_112233"
        val encoded = URLEncoder.encode(inner, StandardCharsets.UTF_8.name())
        val gmailWrapped = "https://www.google.com/url?q=$encoded&source=gmail&ust=1700000000"

        val parsed = parseFirebaseEmailActionLink(gmailWrapped)
        assertNotNull(parsed)
        assertEquals(EmailActionMode.VERIFY_EMAIL, parsed!!.mode)
        assertEquals("VERIFY_CODE_112233", parsed.oobCode)
        assertTrue(isTrustedFirebaseActionUrl(gmailWrapped))
    }

    @Test
    fun parseNestedLinkParameter_extractsInnerCode() {
        val inner = "https://$FIREBASE_AUTH_HOST_PRIMARY/__/auth/action?mode=recoverEmail&oobCode=RECOVER_556677"
        val encoded = URLEncoder.encode(inner, StandardCharsets.UTF_8.name())
        val outer = "https://$FIREBASE_AUTH_HOST_PRIMARY/__/auth/links?link=$encoded"

        val parsed = parseFirebaseEmailActionLink(outer)
        assertNotNull(parsed)
        assertEquals(EmailActionMode.RECOVER_EMAIL, parsed!!.mode)
        assertEquals("RECOVER_556677", parsed.oobCode)
    }

    @Test
    fun parseEmbeddedUrlFromCopiedEmailText() {
        val text = "Reset password here: <https://$FIREBASE_AUTH_HOST_PRIMARY/__/auth/action?mode=resetPassword&oobCode=EMBEDDED_CODE_444> thank you."
        val parsed = parseFirebaseEmailActionLink(text)

        assertNotNull(parsed)
        assertEquals(EmailActionMode.RESET_PASSWORD, parsed!!.mode)
        assertEquals("EMBEDDED_CODE_444", parsed.oobCode)
    }

    @Test
    fun parseRawOobCode_marksAsRawAndUnknownMode() {
        val parsed = parseFirebaseEmailActionLink("  AbCdEf123456_ghIj-789  ")
        assertNotNull(parsed)
        assertTrue(parsed!!.isRawCode)
        assertEquals(EmailActionMode.UNKNOWN, parsed.mode)
        assertEquals("AbCdEf123456_ghIj-789", parsed.oobCode)
    }

    @Test
    fun parseInvalidOrUntrustedUrls_returnsNull() {
        assertNull(parseFirebaseEmailActionLink(""))
        assertNull(parseFirebaseEmailActionLink("https://evil.example.com/__/auth/action?mode=resetPassword&oobCode=ABC123456789"))
        assertNull(parseFirebaseEmailActionLink("https://$FIREBASE_AUTH_HOST_PRIMARY/__/auth/action?mode=resetPassword"))
        assertNull(parseFirebaseEmailActionLink("short"))
        assertFalse(isTrustedFirebaseActionUrl("https://evil.example.com/__/auth/action?oobCode=ABC123456789"))
    }

    @Test
    fun expiredOrUsedErrorDetection_andFriendlyMessage() {
        assertTrue(isActionCodeExpiredOrUsedError("Your request to reset your password has expired or the link has already been used"))
        assertTrue(isActionCodeExpiredOrUsedError("ERROR_EXPIRED_ACTION_CODE"))
        assertFalse(isActionCodeExpiredOrUsedError("Network timeout"))

        val ex = IllegalStateException("The action code is invalid or expired.")
        assertTrue(isActionCodeExpiredOrUsedThrowable(ex))
        val msg = friendlyActionCodeFailureMessage(ex, EmailActionMode.RESET_PASSWORD)
        assertTrue(msg.contains("password reset", ignoreCase = true))
        assertTrue(msg.contains("Send Fresh Link"))
    }

    @Test
    fun passwordStrengthEvaluation_ranksCorrectly() {
        assertEquals(PasswordStrengthLevel.WEAK, evaluatePasswordStrength("1234").level)
        assertEquals(PasswordStrengthLevel.FAIR, evaluatePasswordStrength("legal123").level)
        assertEquals(PasswordStrengthLevel.STRONG, evaluatePasswordStrength("Advocate@2026!").level)
    }
}
