package com.travelmate.android.ui.components.auth

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.AsyncImage
import com.travelmate.android.data.local.SessionManager
import com.travelmate.android.data.remote.ApiClient
import com.travelmate.android.ui.theme.TmHeroBlue
import com.travelmate.android.ui.theme.TmNavy

/**
 * Hero Header toàn chiều rộng cho màn hình Xác thực:
 * - Tự điều chỉnh chiều cao mượt theo mode Đăng nhập (220–260dp) / Đăng ký (150–180dp).
 * - Animation 2 (Slow Zoom 1.0 -> 1.04) tạm dừng khi bàn phím mở, ứng dụng nền hoặc giảm chuyển động.
 * - Nền gradient phủ tối phía trên bảo đảm TRAVEL (#168BFF), MATE (#FFC107) và tiêu đề đạt tương phản >= 4.5:1.
 */
@Composable
fun AuthHeroHeader(
    mode: AuthMode,
    sessionManager: SessionManager?,
    playBrandIntro: Boolean,
    onBrandIntroFinished: () -> Unit,
    isImeVisible: Boolean,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier
) {
    val isPreview = LocalInspectionMode.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var isForeground by remember(lifecycleOwner) {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, _ ->
            isForeground = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val motionEnabled = !isPreview && isForeground && !isImeVisible && !reducedMotion
    val bgZoom = remember { Animatable(1.0f) }

    LaunchedEffect(motionEnabled) {
        if (!motionEnabled) return@LaunchedEffect
        while (true) {
            bgZoom.animateTo(
                targetValue = 1.04f,
                animationSpec = tween(durationMillis = 16000, easing = LinearEasing)
            )
            bgZoom.animateTo(
                targetValue = 1.0f,
                animationSpec = tween(durationMillis = 16000, easing = LinearEasing)
            )
        }
    }

    val heroImageUrl = remember(sessionManager) {
        if (sessionManager != null) {
            ApiClient.resolveImageUrl(sessionManager, "/media/destinations/demo/mienbac-nb.jpg")
        } else {
            null
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val compactScreen = maxWidth < 350.dp
        val targetHeight = AuthPolicy.heroHeightDp(mode, compactScreen).dp
        val animatedHeight by androidx.compose.animation.core.animateDpAsState(
            targetValue = targetHeight,
            animationSpec = tween(
                durationMillis = if (reducedMotion) 0 else 300,
                easing = FastOutSlowInEasing
            ),
            label = "authHeroHeight"
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(animatedHeight)
                .clipToBounds()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFF08182E),
                            TmNavy,
                            Color(0xFF145299),
                            TmHeroBlue
                        )
                    )
                )
        ) {
            if (!heroImageUrl.isNullOrBlank()) {
                AsyncImage(
                    model = heroImageUrl,
                    contentDescription = "Cảnh quan thiên nhiên Việt Nam",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val s = bgZoom.value
                            scaleX = s
                            scaleY = s
                        }
                )
            }

            // Lớp gradient overlay giúp chữ trên ảnh sắc nét và giữ độ tương phản cao
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0xDC08182E),
                                Color(0x9E0B2242),
                                Color(0xD408182E)
                            )
                        )
                    )
            )

            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 30.dp)
            ) {
                TravelMateAnimatedBrandHeader(
                    playIntro = playBrandIntro,
                    reducedMotion = reducedMotion,
                    onIntroFinished = onBrandIntroFinished
                )
                Spacer(Modifier.height(2.dp))
            }
        }
    }
}
