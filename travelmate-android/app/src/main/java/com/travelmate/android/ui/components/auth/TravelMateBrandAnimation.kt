package com.travelmate.android.ui.components.auth

import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.travelmate.android.ui.theme.TmBrandYellow
import com.travelmate.android.ui.theme.TmHeroBlue
import com.travelmate.android.ui.theme.TmIceBlue
import com.travelmate.android.ui.theme.TmNavy
import kotlinx.coroutines.delay
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.roundToInt

/**
 * Đọc cài đặt hệ thống Android `ANIMATOR_DURATION_SCALE == 0` để tôn trọng tùy chọn giảm chuyển động.
 */
@Composable
fun rememberReducedMotionEnabled(): Boolean {
    val context = LocalContext.current

    fun readScale(): Float = runCatching {
        Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f
        )
    }.getOrDefault(1f)

    var reduced by remember { mutableStateOf(readScale() <= 0f) }

    DisposableEffect(context) {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                reduced = readScale() <= 0f
            }
        }
        runCatching {
            context.contentResolver.registerContentObserver(
                Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE),
                false,
                observer
            )
        }
        onDispose {
            runCatching { context.contentResolver.unregisterContentObserver(observer) }
        }
    }
    return reduced
}

/**
 * Biểu tượng xe buýt du lịch TravelMate vẽ bằng Compose Canvas (không bitmap nặng hay video).
 */
@Composable
fun TravelMateBusGlyph(
    modifier: Modifier = Modifier,
    bodyColor: Color = Color.White,
    accentStripeColor: Color = TmBrandYellow,
    windowColor: Color = TmHeroBlue,
    wheelColor: Color = TmNavy
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        // Thân xe bo tròn hướng từ trái sang phải
        val bodyTop = h * 0.14f
        val bodyHeight = h * 0.66f
        val corner = CornerRadius(h * 0.16f, h * 0.16f)
        drawRoundRect(
            color = bodyColor,
            topLeft = Offset(w * 0.04f, bodyTop),
            size = Size(w * 0.92f, bodyHeight),
            cornerRadius = corner
        )

        // Dải nhấn thương hiệu chạy ngang thân xe
        drawRoundRect(
            color = accentStripeColor,
            topLeft = Offset(w * 0.06f, bodyTop + bodyHeight * 0.60f),
            size = Size(w * 0.88f, bodyHeight * 0.14f),
            cornerRadius = CornerRadius(h * 0.05f, h * 0.05f)
        )

        // Hàng cửa sổ hành khách & kính lái phía trước bên phải
        val winTop = bodyTop + bodyHeight * 0.18f
        val winHeight = bodyHeight * 0.34f
        val winRadius = CornerRadius(h * 0.06f, h * 0.06f)
        drawRoundRect(
            color = windowColor,
            topLeft = Offset(w * 0.12f, winTop),
            size = Size(w * 0.19f, winHeight),
            cornerRadius = winRadius
        )
        drawRoundRect(
            color = windowColor,
            topLeft = Offset(w * 0.35f, winTop),
            size = Size(w * 0.19f, winHeight),
            cornerRadius = winRadius
        )
        drawRoundRect(
            color = windowColor,
            topLeft = Offset(w * 0.58f, winTop),
            size = Size(w * 0.28f, winHeight),
            cornerRadius = CornerRadius(h * 0.09f, h * 0.09f)
        )

        // Đèn pha trước bên phải
        drawCircle(
            color = accentStripeColor,
            radius = h * 0.06f,
            center = Offset(w * 0.91f, bodyTop + bodyHeight * 0.78f)
        )

        // Hai bánh xe cân đối
        val wheelY = bodyTop + bodyHeight + h * 0.02f
        val outerR = h * 0.13f
        val innerR = h * 0.055f
        listOf(w * 0.25f, w * 0.74f).forEach { cx ->
            drawCircle(color = wheelColor, radius = outerR, center = Offset(cx, wheelY))
            drawCircle(color = TmIceBlue, radius = innerR, center = Offset(cx, wheelY))
        }
    }
}

/**
 * ANIMATION 1 – TRAVELMATE BRAND INTRO:
 * Xe buýt chạy nhẹ từ trái sang phải kéo chữ TRAVEL (#168BFF) và MATE (#FFC107) xuất hiện tuần tự,
 * sau đó logo đứng cố định trên Hero Header; không chặn thao tác nhập liệu và không chạy lại khi chuyển tab.
 */
@Composable
fun TravelMateAnimatedBrandHeader(
    playIntro: Boolean,
    reducedMotion: Boolean,
    onIntroFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val progress = remember(playIntro, reducedMotion) {
        Animatable(if (playIntro && !reducedMotion) 0f else 1f)
    }

    LaunchedEffect(playIntro, reducedMotion) {
        if (playIntro && !reducedMotion) {
            progress.snapTo(0f)
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = AuthPolicy.BRAND_INTRO_DURATION_MS,
                    easing = FastOutSlowInEasing
                )
            )
            onIntroFinished()
        } else if (playIntro) {
            onIntroFinished()
        }
    }

    val p = progress.value
    val travelChars = "TRAVEL"
    val mateChars = "MATE"
    val totalChars = travelChars.length + mateChars.length

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val density = LocalDensity.current
            val trackWidthPx = with(density) { (maxWidth.coerceAtMost(210.dp)).toPx() }
            val busTravelPx = trackWidthPx * p.coerceIn(0f, 1f)
            val busAlpha = when {
                !playIntro || reducedMotion -> 1f
                p < 0.75f -> 1f
                p < 0.92f -> ((0.92f - p) / 0.17f).coerceIn(0f, 1f)
                else -> ((p - 0.92f) / 0.08f).coerceIn(0f, 1f)
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                // Badge logo xe buýt cố định sau khi intro kết thúc
                val docked = !playIntro || reducedMotion || p >= 0.85f
                Box(
                    modifier = Modifier
                        .size(width = 38.dp, height = 28.dp)
                        .graphicsLayer {
                            alpha = if (docked) 1f else 0f
                        },
                    contentAlignment = Alignment.Center
                ) {
                    TravelMateBusGlyph(modifier = Modifier.size(width = 36.dp, height = 26.dp))
                }

                Spacer(Modifier.width(8.dp))

                Box(modifier = Modifier.clipToBounds()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        travelChars.forEachIndexed { idx, ch ->
                            val threshold = (idx + 0.35f) / (totalChars + 1f)
                            val charAlpha = if (!playIntro || reducedMotion) 1f else ((p - threshold) * 6f).coerceIn(0f, 1f)
                            Text(
                                text = ch.toString(),
                                color = TmHeroBlue,
                                fontSize = 23.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.8.sp,
                                modifier = Modifier.alpha(charAlpha)
                            )
                        }
                        mateChars.forEachIndexed { idx, ch ->
                            val globalIdx = travelChars.length + idx
                            val threshold = (globalIdx + 0.35f) / (totalChars + 1f)
                            val charAlpha = if (!playIntro || reducedMotion) 1f else ((p - threshold) * 6f).coerceIn(0f, 1f)
                            Text(
                                text = ch.toString(),
                                color = TmBrandYellow,
                                fontSize = 23.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.8.sp,
                                modifier = Modifier.alpha(charAlpha)
                            )
                        }
                    }
                }
            }

            // Xe buýt chạy từ trái sang phải trong giai đoạn intro (0f -> 0.82f)
            if (playIntro && !reducedMotion && p < 0.85f) {
                Box(
                    modifier = Modifier
                        .offset { IntOffset(busTravelPx.roundToInt(), 0) }
                        .graphicsLayer { alpha = busAlpha }
                ) {
                    TravelMateBusGlyph(modifier = Modifier.size(width = 38.dp, height = 27.dp))
                }
            }
        }

        Text(
            text = "KHỞI ĐẦU MỌI HÀNH TRÌNH",
            color = Color.White,
            fontSize = 18.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 0.6.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * ANIMATION 6 – LOGIN SUCCESS TRANSITION:
 * Sau khi xác thực thành công:
 *   xe buýt TravelMate chạy từ trái sang phải kéo dải chuyển cảnh xanh lam che toàn màn hình ->
 *   điều hướng Trang chủ tại thời điểm màn hình đã được che ->
 *   dải chuyển cảnh mờ dần để Trang chủ xuất hiện mượt mà.
 */
@Composable
fun LoginSuccessTransitionOverlay(
    visible: Boolean,
    reducedMotion: Boolean,
    onCoveredScreen: () -> Unit,
    onTransitionFinished: () -> Unit
) {
    val coveredDispatched = remember(visible) { AtomicBoolean(false) }
    val progress = remember(visible) { Animatable(0f) }

    LaunchedEffect(visible, reducedMotion) {
        if (!visible) return@LaunchedEffect

        if (reducedMotion) {
            if (coveredDispatched.compareAndSet(false, true)) {
                onCoveredScreen()
            }
            delay(140)
            onTransitionFinished()
            return@LaunchedEffect
        }

        progress.snapTo(0f)
        // Giai đoạn 1: xe buýt + lớp phủ xanh chạy che toàn màn hình
        progress.animateTo(
            targetValue = 0.58f,
            animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing)
        )
        if (coveredDispatched.compareAndSet(false, true)) {
            onCoveredScreen()
        }
        // Giữ 1 nhịp ngắn để NavHost dựng xong HomeScreen phía dưới
        delay(90)
        // Giai đoạn 2: lớp chuyển cảnh mờ dần trả lại HomeScreen
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 380, easing = FastOutSlowInEasing)
        )
        onTransitionFinished()
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(120)),
        exit = fadeOut(tween(150)),
        modifier = Modifier
            .fillMaxSize()
            .zIndex(40f)
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val density = LocalDensity.current
            val widthPx = with(density) { maxWidth.toPx() }
            val p = progress.value

            val curtainWidthFraction = if (reducedMotion) 1f else (p / 0.54f).coerceIn(0f, 1f)
            val overlayAlpha = if (reducedMotion) {
                0.85f
            } else if (p <= 0.62f) {
                1f
            } else {
                (1f - (p - 0.62f) / 0.38f).coerceIn(0f, 1f)
            }

            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(curtainWidthFraction)
                    .graphicsLayer { alpha = overlayAlpha }
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(TmNavy, TmHeroBlue)
                        )
                    )
            )

            // Cụm logo giữa màn hình khi rèm đã phủ kín
            val centerLogoAlpha = when {
                reducedMotion -> 1f
                p < 0.30f -> 0f
                p < 0.55f -> ((p - 0.30f) / 0.25f).coerceIn(0f, 1f)
                else -> overlayAlpha
            }

            if (centerLogoAlpha > 0.02f) {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .graphicsLayer { alpha = centerLogoAlpha }
                        .padding(horizontal = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    TravelMateBusGlyph(modifier = Modifier.size(width = 76.dp, height = 54.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "TRAVEL",
                            color = Color.White,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.8.sp
                        )
                        Text(
                            text = "MATE",
                            color = TmBrandYellow,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.8.sp
                        )
                    }
                    Text(
                        text = "Sẵn sàng cho hành trình mới",
                        color = TmIceBlue,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            // Xe buýt dẫn đầu mép rèm màu xanh lam ở giai đoạn quét qua màn hình
            if (!reducedMotion && p in 0.01f..0.60f) {
                val busX = (widthPx * curtainWidthFraction - with(density) { 46.dp.toPx() }).coerceAtLeast(-20f)
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .offset { IntOffset(busX.roundToInt(), 0) }
                        .graphicsLayer { alpha = overlayAlpha }
                ) {
                    TravelMateBusGlyph(modifier = Modifier.size(width = 68.dp, height = 48.dp))
                }
            }
        }
    }
}
