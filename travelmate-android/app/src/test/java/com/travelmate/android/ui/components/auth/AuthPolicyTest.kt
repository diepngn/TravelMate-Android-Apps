package com.travelmate.android.ui.components.auth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthPolicyTest {

    @Test
    fun validateLogin_checksEmailAndBlankPassword() {
        val invalid = AuthPolicy.validateLogin("invalid-email", "")
        assertFalse(invalid.isValid)
        assertTrue(invalid.emailError != null)
        assertTrue(invalid.passwordError != null)

        val valid = AuthPolicy.validateLogin("khach@travelmate.vn", "secret123")
        assertTrue(valid.isValid)
        assertNull(valid.emailError)
        assertNull(valid.passwordError)
    }

    @Test
    fun validateRegister_enforcesBackendContractAndTermsCheckbox() {
        val missingAll = AuthPolicy.validateRegister(
            firstName = "",
            lastName = "",
            phone = "123",
            email = "bad",
            password = "123",
            confirmPassword = "456",
            agreedTerms = false
        )
        assertFalse(missingAll.isValid)
        assertTrue(missingAll.firstNameError != null)
        assertTrue(missingAll.lastNameError != null)
        assertTrue(missingAll.phoneError != null)
        assertTrue(missingAll.emailError != null)
        assertTrue(missingAll.passwordError != null)
        assertTrue(missingAll.confirmPasswordError != null)
        assertTrue(missingAll.termsError != null)

        val validWithPhone = AuthPolicy.validateRegister(
            firstName = "Nguyễn",
            lastName = "Văn An",
            phone = "0912345678",
            email = "an@travelmate.vn",
            password = "Pass1234",
            confirmPassword = "Pass1234",
            agreedTerms = true
        )
        assertTrue(validWithPhone.isValid)

        val validOptionalBlankPhone = AuthPolicy.validateRegister(
            firstName = "Lê",
            lastName = "Minh",
            phone = "",
            email = "minh@travelmate.vn",
            password = "abcdef",
            confirmPassword = "abcdef",
            agreedTerms = true
        )
        assertTrue(validOptionalBlankPhone.isValid)
    }

    @Test
    fun sanitizeAuthError_stripsServerIpsUrlsAndJavaExceptions() {
        val fallback = "Không thể kết nối máy chủ TravelMate. Vui lòng thử lại."
        assertEquals(fallback, AuthPolicy.sanitizeAuthError("Failed to connect to /100.64.214.6:8080"))
        assertEquals(fallback, AuthPolicy.sanitizeAuthError("http://127.0.0.1:8080/api/v1/auth/login timeout"))
        assertEquals(fallback, AuthPolicy.sanitizeAuthError("java.net.SocketTimeoutException: timeout"))
        assertEquals("Email này đã được đăng ký.", AuthPolicy.sanitizeAuthError("Email này đã được đăng ký."))
    }

    @Test
    fun formatForgotPasswordNotice_handlesRealResetLinkStatuses() {
        val (sentMsg, sentOk) = AuthPolicy.formatForgotPasswordNotice("EMAIL_SENT", null)
        assertTrue(sentOk)
        assertTrue(sentMsg.contains("email", ignoreCase = true))

        val (demoMsg, demoOk) = AuthPolicy.formatForgotPasswordNotice("DEMO_LINK_CREATED", "Nếu email tồn tại...")
        assertTrue(demoOk)
        assertTrue(demoMsg.contains("liên kết đặt lại mật khẩu", ignoreCase = true))

        val (failMsg, failOk) = AuthPolicy.formatForgotPasswordNotice("EMAIL_SEND_FAILED", null)
        assertFalse(failOk)
        assertTrue(failMsg.contains("thử lại", ignoreCase = true))
    }

    @Test
    fun heroHeightsAndActionClickability_adaptPerModeAndSubmitState() {
        assertTrue(AuthPolicy.heroHeightDp(AuthMode.LOGIN, false) in 220..260)
        assertTrue(AuthPolicy.heroHeightDp(AuthMode.REGISTER, false) in 150..180)
        assertTrue(AuthPolicy.heroHeightDp(AuthMode.LOGIN, true) > AuthPolicy.heroHeightDp(AuthMode.REGISTER, true))

        assertTrue(AuthPolicy.isActionClickable(AuthSubmitState.IDLE))
        assertFalse(AuthPolicy.isActionClickable(AuthSubmitState.LOADING))
        assertFalse(AuthPolicy.isActionClickable(AuthSubmitState.SUCCESS))
    }
}
