package com.travelmate.android.ui.components.auth

import com.travelmate.android.ui.components.account.AccountPolicy
import java.util.Locale

enum class AuthMode {
    LOGIN,
    REGISTER
}

enum class AuthSubmitState {
    IDLE,
    LOADING,
    SUCCESS
}

data class LoginValidationResult(
    val emailError: String? = null,
    val passwordError: String? = null
) {
    val isValid: Boolean
        get() = emailError == null && passwordError == null
}

data class RegisterValidationResult(
    val firstNameError: String? = null,
    val lastNameError: String? = null,
    val phoneError: String? = null,
    val emailError: String? = null,
    val passwordError: String? = null,
    val confirmPasswordError: String? = null,
    val termsError: String? = null
) {
    val isValid: Boolean
        get() = firstNameError == null &&
            lastNameError == null &&
            phoneError == null &&
            emailError == null &&
            passwordError == null &&
            confirmPasswordError == null &&
            termsError == null
}

/**
 * Logic thuần phục vụ xác thực Khách hàng TravelMate:
 * - Đồng bộ quy tắc hợp lệ theo `AuthDtos.LoginRequest` & `AuthDtos.RegisterRequest` của Backend.
 * - Tuyệt đối không tự tách sai họ/tên, không rò rỉ địa chỉ IP/chi tiết kỹ thuật vào UI,
 *   và ngăn gửi trùng khi đang loading hoặc chuyển cảnh thành công.
 */
object AuthPolicy {

    const val MIN_REGISTER_PASSWORD_LENGTH = 6
    const val MAX_REGISTER_PASSWORD_LENGTH = 72
    const val FORGOT_PASSWORD_COOLDOWN_SECONDS = 30
    const val BRAND_INTRO_DURATION_MS = 1450
    const val SUCCESS_TRANSITION_DURATION_MS = 980

    private val emailRegex = Regex("""^[A-Za-z0-9._%+\-]+@[A-Za-z0-9.\-]+\.[A-Za-z]{2,}$""")

    fun validateEmail(raw: String): String? {
        val trimmed = raw.trim()
        return when {
            trimmed.isEmpty() -> "Vui lòng nhập email."
            !emailRegex.matches(trimmed) -> "Email chưa đúng định dạng."
            else -> null
        }
    }

    fun validateLogin(email: String, password: String): LoginValidationResult {
        val emailErr = validateEmail(email)
        val passErr = if (password.isBlank()) "Vui lòng nhập mật khẩu." else null
        return LoginValidationResult(emailError = emailErr, passwordError = passErr)
    }

    fun validateRegister(
        firstName: String,
        lastName: String,
        phone: String,
        email: String,
        password: String,
        confirmPassword: String,
        agreedTerms: Boolean
    ): RegisterValidationResult {
        val fn = firstName.trim()
        val ln = lastName.trim()

        val firstNameErr = when {
            fn.isEmpty() -> "Vui lòng nhập họ."
            fn.length > 50 -> "Họ tối đa 50 ký tự."
            else -> null
        }
        val lastNameErr = when {
            ln.isEmpty() -> "Vui lòng nhập tên."
            ln.length > 50 -> "Tên tối đa 50 ký tự."
            else -> null
        }
        val phoneErr = AccountPolicy.validatePhone(phone)
        val emailErr = validateEmail(email)
        val passErr = when {
            password.isEmpty() -> "Vui lòng nhập mật khẩu."
            password.length < MIN_REGISTER_PASSWORD_LENGTH ->
                "Mật khẩu tối thiểu $MIN_REGISTER_PASSWORD_LENGTH ký tự."
            password.length > MAX_REGISTER_PASSWORD_LENGTH ->
                "Mật khẩu tối đa $MAX_REGISTER_PASSWORD_LENGTH ký tự."
            else -> null
        }
        val confirmErr = when {
            confirmPassword.isEmpty() -> "Vui lòng xác nhận mật khẩu."
            confirmPassword != password -> "Mật khẩu xác nhận chưa trùng khớp."
            else -> null
        }
        val termsErr = if (!agreedTerms) {
            "Vui lòng đồng ý với Điều khoản và Chính sách TravelMate."
        } else null

        return RegisterValidationResult(
            firstNameError = firstNameErr,
            lastNameError = lastNameErr,
            phoneError = phoneErr,
            emailError = emailErr,
            passwordError = passErr,
            confirmPasswordError = confirmErr,
            termsError = termsErr
        )
    }

    fun sanitizeAuthError(rawMessage: String?, fallback: String = "Không thể kết nối máy chủ TravelMate. Vui lòng thử lại."): String {
        val cleaned = rawMessage?.trim().orEmpty()
        if (cleaned.isEmpty()) return fallback
        val lower = cleaned.lowercase(Locale.ROOT)
        val isTechnical = lower.contains("http://") ||
            lower.contains("https://") ||
            lower.contains("failed to connect") ||
            lower.contains("unable to resolve host") ||
            lower.contains("socket") ||
            lower.contains("timeout") ||
            lower.contains("timed out") ||
            lower.contains("connection refused") ||
            lower.contains("network is unreachable") ||
            lower.contains("127.0.0.1") ||
            lower.contains("10.0.2.2") ||
            lower.contains("100.64.") ||
            lower.contains(":8080") ||
            lower.startsWith("java.") ||
            lower.startsWith("javax.") ||
            Regex("""\b\d{1,3}(?:\.\d{1,3}){3}\b""").containsMatchIn(cleaned)
        return if (isTechnical) fallback else cleaned
    }

    fun formatForgotPasswordNotice(deliveryStatus: String?, serverMessage: String?): Pair<String, Boolean> {
        val neutralBase = serverMessage?.takeIf { it.isNotBlank() }
            ?: "Nếu email tồn tại trong hệ thống, hướng dẫn đặt lại mật khẩu đã được gửi."
        return when (deliveryStatus?.trim()?.uppercase(Locale.ROOT)) {
            "EMAIL_SENT" ->
                "Hướng dẫn kèm liên kết đặt lại mật khẩu đã được gửi qua email. Vui lòng kiểm tra hộp thư đến hoặc thư rác." to true
            "DEMO_LINK_CREATED", "ACCEPTED" ->
                "$neutralBase Hệ thống hiện sử dụng liên kết đặt lại mật khẩu qua email (máy chủ demo chưa gửi email thật hoặc chưa cấu hình SMTP)." to true
            "EMAIL_SEND_FAILED" ->
                "Chưa thể gửi email đặt lại mật khẩu do sự cố dịch vụ thư. Vui lòng thử lại sau." to false
            else -> neutralBase to true
        }
    }

    fun heroHeightDp(mode: AuthMode, compactScreen: Boolean): Int {
        return when (mode) {
            AuthMode.LOGIN -> if (compactScreen) 216 else 244
            AuthMode.REGISTER -> if (compactScreen) 148 else 168
        }
    }

    fun isActionClickable(submitState: AuthSubmitState): Boolean =
        submitState == AuthSubmitState.IDLE
}
