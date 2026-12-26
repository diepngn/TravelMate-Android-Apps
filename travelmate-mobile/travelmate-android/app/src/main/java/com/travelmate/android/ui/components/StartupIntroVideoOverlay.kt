package com.travelmate.android.ui.components

import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.view.Surface
import android.view.TextureView
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.NavigateNext
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.travelmate.android.R
import kotlinx.coroutines.delay
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.min

internal object StartupIntroMath {
    /**
     * Tính hệ số tỷ lệ chuẩn trên TextureView để hiển thị đúng tỷ lệ video (không méo, không cắt ngang logo).
     */
    fun computeAspectFitScale(
        viewWidth: Float,
        viewHeight: Float,
        videoWidth: Float,
        videoHeight: Float
    ): Pair<Float, Float> {
        if (viewWidth <= 0f || viewHeight <= 0f || videoWidth <= 0f || videoHeight <= 0f) {
            return 1f to 1f
        }
        val scale = min(viewWidth / videoWidth, viewHeight / videoHeight)
        return ((videoWidth * scale) / viewWidth) to ((videoHeight * scale) / viewHeight)
    }
}

/**
 * Màn hình phát video giới thiệu TravelMate khi khởi động app (cold start),
 * hỗ trợ âm thanh gốc, giữ đúng tỷ lệ trên mọi màn hình và nút "Bỏ qua" ở góc trên bên phải.
 */
@Composable
fun StartupIntroVideoOverlay(
    onFinished: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val latestOnFinished by rememberUpdatedState(onFinished)

    val completedGuard = remember { AtomicBoolean(false) }
    var firstFrameReady by remember { mutableStateOf(false) }
    var exiting by remember { mutableStateOf(false) }
    var mediaPlayerRef by remember { mutableStateOf<MediaPlayer?>(null) }
    var isPreparedRef by remember { mutableStateOf(false) }
    var videoRatio by remember { mutableFloatStateOf(9f / 16f) }

    val topSkyColor = Color(0xFFDCE6EC)
    val bottomFloorColor = Color(0xFFF1F5F8)
    val backdropBrush = remember {
        Brush.verticalGradient(listOf(topSkyColor, Color(0xFFE7EFF4), bottomFloorColor))
    }

    fun triggerFinish() {
        if (completedGuard.compareAndSet(false, true)) {
            exiting = true
        }
    }

    LaunchedEffect(exiting) {
        if (exiting) {
            delay(240L)
            latestOnFinished()
        }
    }

    // Watchdog bảo vệ không bao giờ kẹt màn hình splash nếu decoder phần cứng gặp lỗi
    LaunchedEffect(Unit) {
        delay(9_500L)
        triggerFinish()
    }

    BackHandler(enabled = true) {
        triggerFinish()
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            val mp = mediaPlayerRef ?: return@LifecycleEventObserver
            when (event) {
                Lifecycle.Event.ON_PAUSE -> runCatching { if (mp.isPlaying) mp.pause() }
                Lifecycle.Event.ON_RESUME -> runCatching {
                    if (isPreparedRef && !completedGuard.get() && !mp.isPlaying) {
                        mp.start()
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            mediaPlayerRef?.let { mp ->
                runCatching { mp.stop() }
                runCatching { mp.reset() }
                runCatching { mp.release() }
            }
            mediaPlayerRef = null
            isPreparedRef = false
        }
    }

    val containerAlpha by animateFloatAsState(
        targetValue = if (exiting) 0f else 1f,
        animationSpec = tween(220),
        label = "introExitAlpha"
    )
    val coverAlpha by animateFloatAsState(
        targetValue = if (firstFrameReady) 0f else 1f,
        animationSpec = tween(160),
        label = "introFirstFrameVeil"
    )

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = containerAlpha }
            .background(backdropBrush)
    ) {
        val containerMaxW = maxWidth
        val containerMaxH = maxHeight
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                TextureView(ctx).apply {
                    isOpaque = false
                    var videoW = 0f
                    var videoH = 0f

                    fun applyVideoTransform(w: Int, h: Int) {
                        if (w <= 0 || h <= 0 || videoW <= 0f || videoH <= 0f) return
                        videoRatio = (videoW / videoH).coerceIn(0.35f, 2.5f)
                        val (sx, sy) = StartupIntroMath.computeAspectFitScale(
                            viewWidth = w.toFloat(),
                            viewHeight = h.toFloat(),
                            videoWidth = videoW,
                            videoHeight = videoH
                        )
                        val matrix = Matrix().apply {
                            setScale(sx, sy, w / 2f, h / 2f)
                        }
                        setTransform(matrix)
                    }

                    surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                        override fun onSurfaceTextureAvailable(surfaceTexture: SurfaceTexture, width: Int, height: Int) {
                            val surface = Surface(surfaceTexture)
                            val player = MediaPlayer()
                            mediaPlayerRef = player
                            runCatching {
                                player.setSurface(surface)
                                player.setAudioAttributes(
                                    AudioAttributes.Builder()
                                        .setUsage(AudioAttributes.USAGE_MEDIA)
                                        .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE)
                                        .build()
                                )
                                player.setVolume(1f, 1f)
                                player.setOnVideoSizeChangedListener { _, vw, vh ->
                                    videoW = vw.toFloat()
                                    videoH = vh.toFloat()
                                    applyVideoTransform(this@apply.width, this@apply.height)
                                }
                                player.setOnInfoListener { _, what, _ ->
                                    if (what == MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START) {
                                        firstFrameReady = true
                                    }
                                    false
                                }
                                player.setOnPreparedListener { mp ->
                                    isPreparedRef = true
                                    videoW = mp.videoWidth.toFloat()
                                    videoH = mp.videoHeight.toFloat()
                                    applyVideoTransform(this@apply.width, this@apply.height)
                                    mp.start()
                                    postDelayed({ firstFrameReady = true }, 120L)
                                }
                                player.setOnCompletionListener {
                                    triggerFinish()
                                }
                                player.setOnErrorListener { _, _, _ ->
                                    triggerFinish()
                                    true
                                }

                                context.resources.openRawResourceFd(R.raw.travelmate_intro).use { afd ->
                                    player.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                                }
                                player.prepareAsync()
                            }.onFailure {
                                triggerFinish()
                            }
                        }

                        override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) {
                            applyVideoTransform(width, height)
                        }

                        override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
                            mediaPlayerRef?.let { mp ->
                                runCatching { mp.stop() }
                                runCatching { mp.release() }
                            }
                            mediaPlayerRef = null
                            isPreparedRef = false
                            return true
                        }

                        override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit
                    }
                }
            }
        )

        // Hòa mượt nhẹ viền trên/dưới giữa khung video và nền trời
        val expectedVideoH = min(containerMaxH.value, containerMaxW.value / videoRatio)
        val verticalGapDp = ((containerMaxH.value - expectedVideoH) * 0.5f).coerceAtLeast(0f).dp
        if (verticalGapDp > 2.dp) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .padding(top = verticalGapDp)
                    .height(22.dp)
                    .background(Brush.verticalGradient(listOf(topSkyColor, Color.Transparent)))
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(bottom = verticalGapDp)
                    .height(22.dp)
                    .background(Brush.verticalGradient(listOf(Color.Transparent, bottomFloorColor)))
            )
        }

        if (coverAlpha > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = coverAlpha }
                    .background(backdropBrush)
            )
        }

        Surface(
            shape = RoundedCornerShape(999.dp),
            color = Color(0xCCFFFFFF),
            border = BorderStroke(1.dp, Color(0x260F172A)),
            shadowElevation = 2.dp,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(top = 14.dp, end = 16.dp)
                .clickable { triggerFinish() }
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.padding(start = 14.dp, end = 8.dp, top = 7.dp, bottom = 7.dp)
            ) {
                Text(
                    text = "Bỏ qua",
                    color = Color(0xFF0F172A),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.NavigateNext,
                    contentDescription = "Bỏ qua video giới thiệu",
                    tint = Color(0xFF0F172A),
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}
