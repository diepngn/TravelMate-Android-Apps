@file:Suppress("DEPRECATION")

package com.travelmate.android.ui.components.auth

import android.app.Activity
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.activity.result.IntentSenderRequest
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.android.gms.auth.api.identity.GetSignInIntentRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.CommonStatusCodes
import com.travelmate.android.ui.theme.TmBorder
import com.travelmate.android.ui.theme.TmMuted
import com.travelmate.android.ui.theme.TmPrimaryButton
import com.travelmate.android.ui.theme.TmTextPrimary

sealed interface GoogleSignInExtractResult {
    data class Success(val idToken: String) : GoogleSignInExtractResult
    data object Cancelled : GoogleSignInExtractResult
    data class Error(val message: String) : GoogleSignInExtractResult
}

object GoogleMobileAuthHelper {
    fun requestSignInIntent(
        context: Context,
        serverClientId: String,
        onReady: (IntentSenderRequest) -> Unit,
        onError: (String) -> Unit
    ) {
        val request = GetSignInIntentRequest.builder()
            .setServerClientId(serverClientId)
            .build()
        Identity.getSignInClient(context)
            .getSignInIntent(request)
            .addOnSuccessListener { pendingIntent: PendingIntent ->
                onReady(IntentSenderRequest.Builder(pendingIntent.intentSender).build())
            }
            .addOnFailureListener { ex ->
                onError(mapApiError(ex))
            }
    }

    fun extractResult(context: Context, resultCode: Int, data: Intent?): GoogleSignInExtractResult {
        if (resultCode != Activity.RESULT_OK && data == null) {
            return GoogleSignInExtractResult.Cancelled
        }
        return try {
            val credential = Identity.getSignInClient(context).getSignInCredentialFromIntent(data)
            val idToken = credential.googleIdToken?.trim().orEmpty()
            if (idToken.isBlank()) {
                GoogleSignInExtractResult.Error("Google không trả về mã xác thực ID Token. Vui lòng thử lại.")
            } else {
                GoogleSignInExtractResult.Success(idToken)
            }
        } catch (ex: Exception) {
            val code = (ex as? ApiException)?.statusCode
            if (code == CommonStatusCodes.CANCELED || code == 12501 || resultCode == Activity.RESULT_CANCELED) {
                GoogleSignInExtractResult.Cancelled
            } else {
                GoogleSignInExtractResult.Error(mapApiError(ex))
            }
        }
    }

    fun signOutSilently(context: Context) {
        runCatching {
            Identity.getSignInClient(context.applicationContext).signOut()
        }
    }

    private fun mapApiError(ex: Exception): String {
        val apiEx = ex as? ApiException
        return when (apiEx?.statusCode) {
            10 -> "Ứng dụng chưa khớp cấu hình Android OAuth (SHA-1 / Package name) trên Google Cloud Console."
            12500 -> "Không thể xác thực Google trên thiết bị này. Hãy kiểm tra tài khoản Google và danh sách Test users."
            16, 12501 -> "Đã hủy đăng nhập Google."
            else -> if (apiEx != null) {
                "Đăng nhập Google thất bại (mã ${apiEx.statusCode})."
            } else {
                ex.localizedMessage?.takeIf { it.isNotBlank() } ?: "Không thể mở hộp thoại đăng nhập Google."
            }
        }
    }
}

@Composable
fun AuthOrDivider(label: String = "hoặc tiếp tục với") {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        HorizontalDivider(modifier = Modifier.weight(1f), color = TmBorder)
        Text(
            text = label,
            fontSize = 12.sp,
            color = TmMuted,
            fontWeight = FontWeight.Medium
        )
        HorizontalDivider(modifier = Modifier.weight(1f), color = TmBorder)
    }
}

@Composable
fun GoogleAuthButton(
    text: String,
    loading: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled && !loading,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, TmBorder),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = Color.White,
            contentColor = TmTextPrimary,
            disabledContainerColor = Color(0xFFF8FAFC),
            disabledContentColor = TmMuted
        ),
        modifier = modifier
            .fillMaxWidth()
            .height(50.dp)
    ) {
        if (loading) {
            CircularProgressIndicator(
                color = TmPrimaryButton,
                strokeWidth = 2.dp,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = "Đang xác thực Google...",
                fontSize = 14.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        } else {
            GoogleLogoMark(modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(10.dp))
            Text(
                text = text,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun GoogleLogoMark(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val strokeWidth = size.minDimension * 0.21f
        val inset = strokeWidth / 2f
        val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
        val topLeft = Offset(inset, inset)

        drawArc(
            color = Color(0xFFEA4335),
            startAngle = -148f,
            sweepAngle = 104f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
        )
        drawArc(
            color = Color(0xFFFBBC05),
            startAngle = 145f,
            sweepAngle = 68f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
        )
        drawArc(
            color = Color(0xFF34A853),
            startAngle = 42f,
            sweepAngle = 104f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
        )
        drawArc(
            color = Color(0xFF4285F4),
            startAngle = -14f,
            sweepAngle = 58f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
        )
        val cy = size.height / 2f
        val barPath = Path().apply {
            moveTo(size.width * 0.50f, cy - strokeWidth * 0.45f)
            lineTo(size.width - inset * 0.35f, cy - strokeWidth * 0.45f)
            lineTo(size.width - inset * 0.35f, cy + strokeWidth * 0.45f)
            lineTo(size.width * 0.50f, cy + strokeWidth * 0.45f)
            close()
        }
        drawPath(barPath, color = Color(0xFF4285F4))
    }
}
