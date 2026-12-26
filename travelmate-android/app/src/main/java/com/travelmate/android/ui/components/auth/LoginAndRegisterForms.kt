package com.travelmate.android.ui.components.auth

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.travelmate.android.ui.theme.TmError
import com.travelmate.android.ui.theme.TmMuted
import com.travelmate.android.ui.theme.TmPrimaryButton
import com.travelmate.android.ui.theme.TmTextPrimary

@Composable
fun LoginForm(
    email: String,
    password: String,
    passwordVisible: Boolean,
    validation: LoginValidationResult,
    serverError: String?,
    submitState: AuthSubmitState,
    reducedMotion: Boolean,
    onEmailChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onTogglePasswordVisibility: () -> Unit,
    onForgotPassword: () -> Unit,
    onSubmit: () -> Unit,
    onSkip: () -> Unit,
    googleLoading: Boolean = false,
    onGoogleClick: (() -> Unit)? = null
) {
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val passwordFocus = remember { FocusRequester() }
    val inputsEnabled = submitState == AuthSubmitState.IDLE

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Chào mừng trở lại!",
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            color = TmTextPrimary
        )

        AuthTextField(
            value = email,
            onValueChange = onEmailChange,
            label = "Email",
            placeholder = "nhap@email.com",
            leadingIcon = Icons.Default.Email,
            errorText = validation.emailError,
            keyboardType = KeyboardType.Email,
            imeAction = ImeAction.Next,
            keyboardActions = KeyboardActions(onNext = { passwordFocus.requestFocus() }),
            enabled = inputsEnabled
        )

        Column(modifier = Modifier.fillMaxWidth()) {
            PasswordTextField(
                value = password,
                onValueChange = onPasswordChange,
                label = "Mật khẩu",
                placeholder = "Nhập mật khẩu",
                visible = passwordVisible,
                onToggleVisibility = onTogglePasswordVisibility,
                errorText = validation.passwordError,
                imeAction = ImeAction.Done,
                keyboardActions = KeyboardActions(
                    onDone = {
                        keyboardController?.hide()
                        focusManager.clearFocus()
                        onSubmit()
                    }
                ),
                enabled = inputsEnabled,
                modifier = Modifier.focusRequester(passwordFocus)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(
                    onClick = onForgotPassword,
                    enabled = inputsEnabled,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(
                        text = "Quên mật khẩu?",
                        color = TmPrimaryButton,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        if (!serverError.isNullOrBlank()) {
            AuthErrorBanner(message = serverError)
        }

        AuthLoadingButton(
            text = "Đăng nhập",
            submitState = submitState,
            reducedMotion = reducedMotion,
            onClick = {
                keyboardController?.hide()
                onSubmit()
            }
        )

        if (onGoogleClick != null) {
            AuthOrDivider()
            GoogleAuthButton(
                text = "Đăng nhập với Google",
                loading = googleLoading,
                enabled = inputsEnabled,
                onClick = {
                    keyboardController?.hide()
                    onGoogleClick()
                }
            )
        }

        TextButton(
            onClick = {
                keyboardController?.hide()
                onSkip()
            },
            enabled = inputsEnabled,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
        ) {
            Text(
                text = "Khám phá ngay →",
                color = TmPrimaryButton,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
fun RegisterForm(
    firstName: String,
    lastName: String,
    phone: String,
    email: String,
    password: String,
    confirmPassword: String,
    passwordVisible: Boolean,
    confirmPasswordVisible: Boolean,
    agreedTerms: Boolean,
    validation: RegisterValidationResult,
    serverError: String?,
    submitState: AuthSubmitState,
    reducedMotion: Boolean,
    onFirstNameChange: (String) -> Unit,
    onLastNameChange: (String) -> Unit,
    onPhoneChange: (String) -> Unit,
    onEmailChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onConfirmPasswordChange: (String) -> Unit,
    onTogglePasswordVisibility: () -> Unit,
    onToggleConfirmVisibility: () -> Unit,
    onAgreedTermsChange: (Boolean) -> Unit,
    onOpenTerms: () -> Unit,
    onOpenPrivacyPolicy: () -> Unit,
    onSubmit: () -> Unit,
    googleLoading: Boolean = false,
    onGoogleClick: (() -> Unit)? = null
) {
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val inputsEnabled = submitState == AuthSubmitState.IDLE

    val termsAnnotated = remember(onOpenTerms, onOpenPrivacyPolicy) {
        val linkStyle = TextLinkStyles(
            style = SpanStyle(
                color = TmPrimaryButton,
                fontWeight = FontWeight.SemiBold,
                textDecoration = TextDecoration.Underline
            )
        )
        buildAnnotatedString {
            append("Tôi đồng ý với ")
            withLink(
                LinkAnnotation.Clickable(
                    tag = "terms",
                    styles = linkStyle,
                    linkInteractionListener = { onOpenTerms() }
                )
            ) {
                append("Điều khoản")
            }
            append(" và ")
            withLink(
                LinkAnnotation.Clickable(
                    tag = "privacy",
                    styles = linkStyle,
                    linkInteractionListener = { onOpenPrivacyPolicy() }
                )
            ) {
                append("Chính sách")
            }
            append(" TravelMate.")
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Tạo tài khoản",
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            color = TmTextPrimary
        )

        // Giữ nguyên hợp đồng Backend (firstName + lastName tách riêng, bố trí đối xứng 2 cột bằng nhau)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top
        ) {
            AuthTextField(
                value = firstName,
                onValueChange = onFirstNameChange,
                label = "Họ",
                placeholder = "Nguyễn",
                leadingIcon = Icons.Default.Person,
                errorText = validation.firstNameError,
                capitalization = KeyboardCapitalization.Words,
                imeAction = ImeAction.Next,
                keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Next) }),
                enabled = inputsEnabled,
                modifier = Modifier.weight(1f)
            )
            AuthTextField(
                value = lastName,
                onValueChange = onLastNameChange,
                label = "Tên",
                placeholder = "Văn An",
                errorText = validation.lastNameError,
                capitalization = KeyboardCapitalization.Words,
                imeAction = ImeAction.Next,
                keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Next) }),
                enabled = inputsEnabled,
                modifier = Modifier.weight(1f)
            )
        }

        AuthTextField(
            value = phone,
            onValueChange = onPhoneChange,
            label = "Số điện thoại",
            placeholder = "0912345678",
            leadingIcon = Icons.Default.Phone,
            errorText = validation.phoneError,
            keyboardType = KeyboardType.Phone,
            imeAction = ImeAction.Next,
            keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Next) }),
            enabled = inputsEnabled
        )

        AuthTextField(
            value = email,
            onValueChange = onEmailChange,
            label = "Email",
            placeholder = "nhap@email.com",
            leadingIcon = Icons.Default.Email,
            errorText = validation.emailError,
            keyboardType = KeyboardType.Email,
            imeAction = ImeAction.Next,
            keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Next) }),
            enabled = inputsEnabled
        )

        PasswordTextField(
            value = password,
            onValueChange = onPasswordChange,
            label = "Mật khẩu",
            placeholder = "Tối thiểu 6 ký tự",
            visible = passwordVisible,
            onToggleVisibility = onTogglePasswordVisibility,
            errorText = validation.passwordError,
            imeAction = ImeAction.Next,
            keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Next) }),
            enabled = inputsEnabled
        )

        PasswordTextField(
            value = confirmPassword,
            onValueChange = onConfirmPasswordChange,
            label = "Xác nhận mật khẩu",
            placeholder = "Nhập lại mật khẩu",
            visible = confirmPasswordVisible,
            onToggleVisibility = onToggleConfirmVisibility,
            errorText = validation.confirmPasswordError,
            imeAction = ImeAction.Done,
            keyboardActions = KeyboardActions(
                onDone = {
                    keyboardController?.hide()
                    focusManager.clearFocus()
                    onSubmit()
                }
            ),
            enabled = inputsEnabled
        )

        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable(enabled = inputsEnabled) { onAgreedTermsChange(!agreedTerms) }
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = agreedTerms,
                    onCheckedChange = if (inputsEnabled) onAgreedTermsChange else null,
                    colors = CheckboxDefaults.colors(
                        checkedColor = TmPrimaryButton,
                        uncheckedColor = TmMuted
                    )
                )
                Text(
                    text = termsAnnotated,
                    fontSize = 13.5.sp,
                    color = TmTextPrimary,
                    lineHeight = 19.sp,
                    modifier = Modifier.weight(1f)
                )
            }
            if (!validation.termsError.isNullOrBlank()) {
                Text(
                    text = validation.termsError,
                    color = TmError,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(start = 12.dp, top = 2.dp)
                )
            }
        }

        if (!serverError.isNullOrBlank()) {
            AuthErrorBanner(message = serverError)
        }

        Spacer(Modifier.height(2.dp))

        AuthLoadingButton(
            text = "Tạo tài khoản",
            submitState = submitState,
            reducedMotion = reducedMotion,
            onClick = {
                keyboardController?.hide()
                onSubmit()
            }
        )

        if (onGoogleClick != null) {
            AuthOrDivider()
            GoogleAuthButton(
                text = "Tiếp tục với Google",
                loading = googleLoading,
                enabled = inputsEnabled,
                onClick = {
                    keyboardController?.hide()
                    onGoogleClick()
                }
            )
        }
    }
}

@Composable
private fun AuthErrorBanner(message: String) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color(0xFFFEF2F2),
        border = BorderStroke(1.dp, Color(0xFFFECACA)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = message,
            color = TmError,
            fontSize = 13.sp,
            lineHeight = 19.sp,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp)
        )
    }
}
