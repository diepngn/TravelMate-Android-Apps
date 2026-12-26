package com.travelmate.android.ui.components.auth

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.travelmate.android.ui.theme.TmBorder
import com.travelmate.android.ui.theme.TmError
import com.travelmate.android.ui.theme.TmHeroBlue
import com.travelmate.android.ui.theme.TmIceBlue
import com.travelmate.android.ui.theme.TmMuted
import com.travelmate.android.ui.theme.TmNavy
import com.travelmate.android.ui.theme.TmPrimaryButton
import com.travelmate.android.ui.theme.TmSuccess
import com.travelmate.android.ui.theme.TmTextPrimary

/**
 * Segmented Control Đăng nhập / Đăng ký với indicator trượt ngang mượt mà.
 */
@Composable
fun AuthModeSwitcher(
    selectedMode: AuthMode,
    onSelectMode: (AuthMode) -> Unit,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(50.dp),
        shape = RoundedCornerShape(16.dp),
        color = TmIceBlue,
        border = BorderStroke(1.dp, TmBorder)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(4.dp)
        ) {
            val segmentWidth = maxWidth / 2
            val targetOffset = if (selectedMode == AuthMode.LOGIN) 0.dp else segmentWidth
            val indicatorOffset by animateDpAsState(
                targetValue = targetOffset,
                animationSpec = tween(
                    durationMillis = if (reducedMotion) 0 else 280,
                    easing = FastOutSlowInEasing
                ),
                label = "authModeIndicator"
            )

            Box(
                modifier = Modifier
                    .offset(x = indicatorOffset)
                    .width(segmentWidth)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(12.dp))
                    .background(TmPrimaryButton)
            )

            Row(modifier = Modifier.fillMaxSize()) {
                AuthModeTabItem(
                    label = "Đăng nhập",
                    selected = selectedMode == AuthMode.LOGIN,
                    reducedMotion = reducedMotion,
                    onClick = { onSelectMode(AuthMode.LOGIN) },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
                AuthModeTabItem(
                    label = "Đăng ký",
                    selected = selectedMode == AuthMode.REGISTER,
                    reducedMotion = reducedMotion,
                    onClick = { onSelectMode(AuthMode.REGISTER) },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
            }
        }
    }
}

@Composable
private fun AuthModeTabItem(
    label: String,
    selected: Boolean,
    reducedMotion: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val textColor by animateColorAsState(
        targetValue = if (selected) Color.White else TmNavy,
        animationSpec = tween(durationMillis = if (reducedMotion) 0 else 200),
        label = "authTabTextColor"
    )
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = textColor,
            fontSize = 14.5.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

@Composable
fun AuthTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    errorText: String? = null,
    keyboardType: KeyboardType = KeyboardType.Text,
    capitalization: KeyboardCapitalization = KeyboardCapitalization.None,
    imeAction: ImeAction = ImeAction.Next,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    enabled: Boolean = true
) {
    var focused by remember { mutableStateOf(false) }
    val iconColor by animateColorAsState(
        targetValue = when {
            errorText != null -> TmError
            focused -> TmHeroBlue
            else -> TmMuted
        },
        animationSpec = tween(durationMillis = 160),
        label = "authFieldIconTint"
    )

    Column(modifier = modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            enabled = enabled,
            singleLine = true,
            label = { Text(label, maxLines = 1) },
            placeholder = { Text(placeholder, color = TmMuted, maxLines = 1) },
            isError = errorText != null,
            leadingIcon = leadingIcon?.let { icon ->
                {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconColor,
                        modifier = Modifier.size(20.dp)
                    )
                }
            },
            keyboardOptions = KeyboardOptions(
                keyboardType = keyboardType,
                capitalization = capitalization,
                imeAction = imeAction,
                autoCorrectEnabled = false
            ),
            keyboardActions = keyboardActions,
            shape = RoundedCornerShape(15.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = TmHeroBlue,
                unfocusedBorderColor = TmBorder,
                errorBorderColor = TmError,
                focusedLabelColor = TmPrimaryButton,
                unfocusedLabelColor = TmMuted,
                cursorColor = TmPrimaryButton,
                focusedContainerColor = Color.White,
                unfocusedContainerColor = Color.White,
                focusedTextColor = TmTextPrimary,
                unfocusedTextColor = TmTextPrimary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 54.dp)
                .onFocusChanged { focused = it.isFocused }
        )

        if (!errorText.isNullOrBlank()) {
            Text(
                text = errorText,
                color = TmError,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                modifier = Modifier.padding(start = 6.dp, top = 4.dp)
            )
        }
    }
}

@Composable
fun PasswordTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    visible: Boolean,
    onToggleVisibility: () -> Unit,
    modifier: Modifier = Modifier,
    errorText: String? = null,
    imeAction: ImeAction = ImeAction.Done,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    enabled: Boolean = true
) {
    var focused by remember { mutableStateOf(false) }
    val iconColor by animateColorAsState(
        targetValue = when {
            errorText != null -> TmError
            focused -> TmHeroBlue
            else -> TmMuted
        },
        animationSpec = tween(durationMillis = 160),
        label = "authPassIconTint"
    )

    Column(modifier = modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            enabled = enabled,
            singleLine = true,
            label = { Text(label, maxLines = 1) },
            placeholder = { Text(placeholder, color = TmMuted, maxLines = 1) },
            isError = errorText != null,
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = null,
                    tint = iconColor,
                    modifier = Modifier.size(20.dp)
                )
            },
            trailingIcon = {
                IconButton(
                    onClick = onToggleVisibility,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = if (visible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                        contentDescription = if (visible) "Ẩn mật khẩu" else "Hiện mật khẩu",
                        tint = TmMuted
                    )
                }
            },
            visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Password,
                imeAction = imeAction,
                autoCorrectEnabled = false
            ),
            keyboardActions = keyboardActions,
            shape = RoundedCornerShape(15.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = TmHeroBlue,
                unfocusedBorderColor = TmBorder,
                errorBorderColor = TmError,
                focusedLabelColor = TmPrimaryButton,
                unfocusedLabelColor = TmMuted,
                cursorColor = TmPrimaryButton,
                focusedContainerColor = Color.White,
                unfocusedContainerColor = Color.White,
                focusedTextColor = TmTextPrimary,
                unfocusedTextColor = TmTextPrimary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 54.dp)
                .onFocusChanged { focused = it.isFocused }
        )

        if (!errorText.isNullOrBlank()) {
            Text(
                text = errorText,
                color = TmError,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                modifier = Modifier.padding(start = 6.dp, top = 4.dp)
            )
        }
    }
}

/**
 * Nút xác thực chính chuẩn Design System (#086BB8, cao 54dp):
 * - Phản hồi chạm mượt (scale 0.97f -> 1.0f trong 140ms).
 * - Không đổi kích thước khi chuyển sang Loading hoặc Success checkmark.
 * - Ngăn nhấn lặp trong lúc chờ mạng hoặc đang chuyển cảnh.
 */
@Composable
fun AuthLoadingButton(
    text: String,
    submitState: AuthSubmitState,
    reducedMotion: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled && submitState == AuthSubmitState.IDLE && !reducedMotion) 0.97f else 1f,
        animationSpec = tween(durationMillis = 140),
        label = "authBtnScale"
    )
    val containerColor by animateColorAsState(
        targetValue = if (submitState == AuthSubmitState.SUCCESS) TmSuccess else TmPrimaryButton,
        animationSpec = tween(durationMillis = if (reducedMotion) 0 else 200),
        label = "authBtnBg"
    )

    Button(
        onClick = {
            if (AuthPolicy.isActionClickable(submitState)) {
                onClick()
            }
        },
        enabled = enabled && submitState != AuthSubmitState.LOADING,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(15.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = Color.White,
            disabledContainerColor = if (submitState == AuthSubmitState.LOADING) containerColor else Color(0xFF94A3B8),
            disabledContentColor = Color.White
        ),
        contentPadding = PaddingValues(horizontal = 16.dp),
        modifier = modifier
            .fillMaxWidth()
            .height(54.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
    ) {
        AnimatedContent(
            targetState = submitState,
            transitionSpec = {
                fadeIn(tween(150)) togetherWith fadeOut(tween(120))
            },
            label = "authBtnContent"
        ) { state ->
            when (state) {
                AuthSubmitState.IDLE -> {
                    Text(
                        text = text,
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1
                    )
                }

                AuthSubmitState.LOADING -> {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.4.dp,
                        modifier = Modifier.size(22.dp)
                    )
                }

                AuthSubmitState.SUCCESS -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = "Thành công",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Thành công",
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}
