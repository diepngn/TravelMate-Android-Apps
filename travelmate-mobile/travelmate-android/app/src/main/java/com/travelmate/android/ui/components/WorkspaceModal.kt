package com.travelmate.android.ui.components

import android.content.Context
import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.Shader
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.travelmate.android.ui.theme.TmBorder
import com.travelmate.android.ui.theme.TmMuted
import com.travelmate.android.ui.theme.TmSlate
import java.util.UUID

private val WorkspaceEnterEasing = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)
private val WorkspaceExitEasing = FastOutLinearInEasing

private const val WORKSPACE_ENTER_MS = 220
private const val WORKSPACE_EXIT_MS = 150
private const val MAX_BACKDROP_BLUR_DP = 10f
private const val BACKDROP_DIM_ALPHA = 0.34f
private const val BACKDROP_SCALE_REDUCTION = 0.024f

internal class WorkspacePortalEntry(
    val id: String,
    initialIsOpen: Boolean,
    initialContent: @Composable () -> Unit
) {
    var isOpen by mutableStateOf(initialIsOpen)
    var content by mutableStateOf(initialContent)
}

@Stable
class WorkspaceModalController {
    internal val portalEntries = mutableStateListOf<WorkspacePortalEntry>()

    internal fun upsert(id: String, isOpen: Boolean, content: @Composable () -> Unit) {
        val existing = portalEntries.firstOrNull { it.id == id }
        if (existing != null) {
            existing.isOpen = isOpen
            existing.content = content
        } else {
            portalEntries.add(WorkspacePortalEntry(id = id, initialIsOpen = isOpen, initialContent = content))
        }
    }

    internal fun remove(id: String) {
        portalEntries.removeAll { it.id == id }
    }
}

val LocalWorkspaceModalController = compositionLocalOf<WorkspaceModalController?> { null }

private fun isReducedMotionEnabled(context: Context): Boolean = runCatching {
    Settings.Global.getFloat(
        context.contentResolver,
        Settings.Global.ANIMATOR_DURATION_SCALE,
        1f
    ) == 0f
}.getOrDefault(false)

/**
 * Container gốc cấp ứng dụng cung cấp:
 * 1) Backdrop Blur GPU (Android 12+ RenderEffect) + Background Scale-down chiều sâu iOS đồng bộ theo trạng thái Modal.
 * 2) Lớp Portal nằm trên toàn bộ Scaffold/NavHost để Modal luôn sắc nét ở 60fps và không bị cắt bởi container cha.
 */
@Composable
fun WorkspaceModalHost(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val controller = remember { WorkspaceModalController() }
    val context = LocalContext.current
    val density = LocalDensity.current
    val reduceMotion = remember(context) { isReducedMotionEnabled(context) }
    val hasTargetOpenModal = controller.portalEntries.any { it.isOpen }

    val backdropProgress = animateFloatAsState(
        targetValue = if (hasTargetOpenModal) 1f else 0f,
        animationSpec = if (hasTargetOpenModal) {
            tween(durationMillis = if (reduceMotion) 80 else WORKSPACE_ENTER_MS, easing = WorkspaceEnterEasing)
        } else {
            tween(durationMillis = if (reduceMotion) 80 else WORKSPACE_EXIT_MS, easing = WorkspaceExitEasing)
        },
        label = "workspaceBackdropProgress"
    )

    CompositionLocalProvider(LocalWorkspaceModalController provides controller) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(TmSlate)
        ) {
            // Lớp nội dung ứng dụng được đẩy lùi nhẹ (scale-down) và làm mờ kính (RenderEffect blur) ở GPU
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val p = backdropProgress.value
                        if (!reduceMotion && p > 0f) {
                            val s = 1f - (BACKDROP_SCALE_REDUCTION * p)
                            scaleX = s
                            scaleY = s
                            val cornerPx = with(density) { (14.dp * p).toPx() }
                            shape = RoundedCornerShape(cornerPx)
                            clip = true
                        }
                        renderEffect = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && p > 0.02f) {
                            val blurPx = with(density) { (MAX_BACKDROP_BLUR_DP * p).dp.toPx() }.coerceAtLeast(1f)
                            AndroidRenderEffect
                                .createBlurEffect(blurPx, blurPx, Shader.TileMode.CLAMP)
                                .asComposeRenderEffect()
                        } else {
                            null
                        }
                    }
            ) {
                content()
            }

            // Lớp Portal render tách biệt ở tầng trên cùng (không bao giờ bị mờ theo nền)
            if (controller.portalEntries.isNotEmpty()) {
                Box(modifier = Modifier.fillMaxSize()) {
                    controller.portalEntries.forEach { entry ->
                        androidx.compose.runtime.key(entry.id) {
                            entry.content()
                        }
                    }
                }
            }
        }
    }
}

/**
 * Portal nền tảng giữ composable sống trong suốt Exit Animation (150ms) rồi mới gỡ khỏi Host.
 */
@Composable
fun WorkspaceOverlayPortal(
    visible: Boolean,
    closeOnOutsideClick: Boolean = true,
    contentAlignment: Alignment = Alignment.Center,
    onDismissRequest: () -> Unit,
    enterTransition: EnterTransition,
    exitTransition: ExitTransition,
    content: @Composable () -> Unit
) {
    val controller = LocalWorkspaceModalController.current
    val portalId = rememberSaveable { "wm_${UUID.randomUUID()}" }
    val context = LocalContext.current
    val reduceMotion = remember(context) { isReducedMotionEnabled(context) }

    val transitionState = remember { MutableTransitionState(false) }
    LaunchedEffect(visible) {
        transitionState.targetState = visible
    }

    val shouldMount = visible || transitionState.currentState || !transitionState.isIdle

    val portalSlotContent: @Composable () -> Unit = {
        WorkspacePortalSurface(
            transitionState = transitionState,
            reduceMotion = reduceMotion,
            closeOnOutsideClick = closeOnOutsideClick,
            contentAlignment = contentAlignment,
            onDismissRequest = onDismissRequest,
            enterTransition = enterTransition,
            exitTransition = exitTransition,
            content = content
        )
    }

    if (controller != null) {
        SideEffect {
            if (shouldMount) {
                controller.upsert(portalId, isOpen = visible, content = portalSlotContent)
            } else {
                controller.remove(portalId)
            }
        }
        DisposableEffect(portalId) {
            onDispose { controller.remove(portalId) }
        }
    } else if (shouldMount) {
        WorkspacePortalSurface(portalSlotContent = portalSlotContent)
    }
}

@Composable
private fun WorkspacePortalSurface(portalSlotContent: @Composable () -> Unit) {
    portalSlotContent()
}

@Composable
private fun WorkspacePortalSurface(
    transitionState: MutableTransitionState<Boolean>,
    reduceMotion: Boolean,
    closeOnOutsideClick: Boolean,
    contentAlignment: Alignment,
    onDismissRequest: () -> Unit,
    enterTransition: EnterTransition,
    exitTransition: ExitTransition,
    content: @Composable () -> Unit
) {
    val isActive = transitionState.targetState || transitionState.currentState
    val scrimAlpha by animateFloatAsState(
        targetValue = if (transitionState.targetState) BACKDROP_DIM_ALPHA else 0f,
        animationSpec = if (transitionState.targetState) {
            tween(durationMillis = if (reduceMotion) 80 else WORKSPACE_ENTER_MS, easing = WorkspaceEnterEasing)
        } else {
            tween(durationMillis = if (reduceMotion) 80 else WORKSPACE_EXIT_MS, easing = WorkspaceExitEasing)
        },
        label = "workspaceScrimAlpha"
    )

    BackHandler(enabled = isActive, onBack = onDismissRequest)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(TmSlate.copy(alpha = scrimAlpha))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                if (closeOnOutsideClick && transitionState.targetState) onDismissRequest()
            }
            .imePadding(),
        contentAlignment = contentAlignment
    ) {
        AnimatedVisibility(
            visibleState = transitionState,
            enter = enterTransition,
            exit = exitTransition
        ) {
            Box(
                modifier = Modifier.clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
            ) {
                content()
            }
        }
    }
}

/**
 * Component hộp thoại tái sử dụng chuẩn Workspace Modal & Backdrop Blur:
 * - Enter: 220ms cubic-bezier(0.16, 1, 0.3, 1) (Scale 0.96 -> 1 + SlideY 10dp -> 0 + Fade)
 * - Exit: 150ms FastOutLinearIn (đóng nhanh hơn mở, tránh cảm giác ì ạch)
 * - Bố cục 3 phần rõ ràng: Header (Tiêu đề + nút X), Body (hỗ trợ cuộn dọc), Footer (căn phải).
 */
@Composable
fun WorkspaceModal(
    visible: Boolean,
    title: String,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    headerIcon: (@Composable () -> Unit)? = null,
    closeOnOutsideClick: Boolean = true,
    scrollableBody: Boolean = true,
    maxWidth: Dp = 500.dp,
    footer: (@Composable RowScope.() -> Unit)? = null,
    body: @Composable ColumnScope.() -> Unit
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val reduceMotion = remember(context) { isReducedMotionEnabled(context) }
    val enterSlidePx = with(density) { 10.dp.roundToPx() }
    val exitSlidePx = with(density) { 6.dp.roundToPx() }

    val enter = if (reduceMotion) {
        fadeIn(tween(80))
    } else {
        fadeIn(tween(WORKSPACE_ENTER_MS, easing = WorkspaceEnterEasing)) +
            scaleIn(
                initialScale = 0.96f,
                animationSpec = tween(WORKSPACE_ENTER_MS, easing = WorkspaceEnterEasing)
            ) +
            slideInVertically(
                initialOffsetY = { enterSlidePx },
                animationSpec = tween(WORKSPACE_ENTER_MS, easing = WorkspaceEnterEasing)
            )
    }

    val exit = if (reduceMotion) {
        fadeOut(tween(80))
    } else {
        fadeOut(tween(WORKSPACE_EXIT_MS, easing = WorkspaceExitEasing)) +
            scaleOut(
                targetScale = 0.98f,
                animationSpec = tween(WORKSPACE_EXIT_MS, easing = WorkspaceExitEasing)
            ) +
            slideOutVertically(
                targetOffsetY = { exitSlidePx },
                animationSpec = tween(WORKSPACE_EXIT_MS, easing = WorkspaceExitEasing)
            )
    }

    WorkspaceOverlayPortal(
        visible = visible,
        closeOnOutsideClick = closeOnOutsideClick,
        contentAlignment = Alignment.Center,
        onDismissRequest = onDismissRequest,
        enterTransition = enter,
        exitTransition = exit
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = Color.White,
            border = BorderStroke(1.dp, Color(0x140F172A)),
            shadowElevation = 24.dp,
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 20.dp)
                .widthIn(max = maxWidth)
                .heightIn(max = 640.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 8.dp, top = 14.dp, bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    headerIcon?.let {
                        Box(contentAlignment = Alignment.Center) { it() }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 17.sp,
                            color = TmSlate,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!subtitle.isNullOrBlank()) {
                            Text(
                                text = subtitle,
                                fontSize = 12.sp,
                                color = TmMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismissRequest,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = "Đóng",
                            tint = TmMuted
                        )
                    }
                }

                HorizontalDivider(color = TmBorder)

                val bodyModifier = if (scrollableBody) {
                    Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 18.dp, vertical = 14.dp)
                } else {
                    Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .padding(horizontal = 18.dp, vertical = 14.dp)
                }
                Column(
                    modifier = bodyModifier,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    content = body
                )

                if (footer != null) {
                    HorizontalDivider(color = TmBorder)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFFF8FAFC))
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                        verticalAlignment = Alignment.CenterVertically,
                        content = footer
                    )
                }
            }
        }
    }
}

/**
 * Portal Bottom Sheet có Backdrop Blur & chuyển động Enter 220ms / Exit 150ms dùng cho Kho Voucher.
 */
@Composable
fun WorkspaceBottomSheetPortal(
    visible: Boolean,
    closeOnOutsideClick: Boolean = true,
    onDismissRequest: () -> Unit,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val reduceMotion = remember(context) { isReducedMotionEnabled(context) }

    val enter = if (reduceMotion) {
        fadeIn(tween(80))
    } else {
        fadeIn(tween(WORKSPACE_ENTER_MS, easing = WorkspaceEnterEasing)) +
            slideInVertically(
                initialOffsetY = { it / 3 },
                animationSpec = tween(WORKSPACE_ENTER_MS, easing = WorkspaceEnterEasing)
            ) +
            scaleIn(
                initialScale = 0.98f,
                animationSpec = tween(WORKSPACE_ENTER_MS, easing = WorkspaceEnterEasing)
            )
    }

    val exit = if (reduceMotion) {
        fadeOut(tween(80))
    } else {
        fadeOut(tween(WORKSPACE_EXIT_MS, easing = WorkspaceExitEasing)) +
            slideOutVertically(
                targetOffsetY = { it / 3 },
                animationSpec = tween(WORKSPACE_EXIT_MS, easing = WorkspaceExitEasing)
            )
    }

    WorkspaceOverlayPortal(
        visible = visible,
        closeOnOutsideClick = closeOnOutsideClick,
        contentAlignment = Alignment.BottomCenter,
        onDismissRequest = onDismissRequest,
        enterTransition = enter,
        exitTransition = exit,
        content = content
    )
}
