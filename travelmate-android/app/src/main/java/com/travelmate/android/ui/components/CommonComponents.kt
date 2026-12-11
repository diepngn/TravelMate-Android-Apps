package com.travelmate.android.ui.components

import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.travelmate.android.R
import com.travelmate.android.data.local.SessionManager
import com.travelmate.android.data.model.ChatbotRequest
import com.travelmate.android.data.remote.TravelMateApi
import com.travelmate.android.ui.theme.TmBlue
import com.travelmate.android.ui.theme.TmBlueDark
import com.travelmate.android.ui.theme.TmSlate
import com.travelmate.android.ui.theme.TmYellow
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.util.Locale

fun formatVnd(amount: Double?): String {
    val valNum = amount ?: 0.0
    val formatted = NumberFormat.getNumberInstance(Locale("vi", "VN")).format(valNum.toLong())
    return "$formatted VND"
}

/**
 * Quy đổi điểm đánh giá thang 10 từ hệ thống sang thang chuẩn 5.0 (làm tròn 1 chữ số thập phân).
 * Ví dụ: 10 -> "5.0", 9.3 -> "4.7", 8 -> "4.0", 7.5 -> "3.8".
 */
fun formatRating5(rawScoreOn10: Number?): String {
    val raw = (rawScoreOn10?.toDouble() ?: 0.0).coerceIn(0.0, 10.0)
    return BigDecimal.valueOf(raw)
        .divide(BigDecimal.valueOf(2), 1, RoundingMode.HALF_UP)
        .toPlainString()
}

@Composable
fun TravelMateLogo(modifier: Modifier = Modifier) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = modifier) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(TmBlue),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Default.Apartment, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(8.dp))
        Text("TRAVEL", fontWeight = FontWeight.ExtraBold, fontSize = 19.sp, color = TmBlue)
        Text("MATE", fontWeight = FontWeight.ExtraBold, fontSize = 19.sp, color = TmYellow)
    }
}

@Composable
fun ServerConfigDialog(
    visible: Boolean = true,
    sessionManager: SessionManager,
    onDismiss: () -> Unit,
    onSaved: () -> Unit
) {
    var url by remember { mutableStateOf(sessionManager.getServerUrl()) }
    LaunchedEffect(visible) {
        if (visible) url = sessionManager.getServerUrl()
    }

    WorkspaceModal(
        visible = visible,
        title = "Kết nối Backend Spring Boot",
        subtitle = "Chọn chế độ kết nối phù hợp với thiết bị của bạn",
        headerIcon = {
            Icon(Icons.Default.Settings, contentDescription = null, tint = TmBlue)
        },
        closeOnOutsideClick = false,
        onDismissRequest = onDismiss,
        footer = {
            TextButton(onClick = onDismiss) { Text("Đóng") }
            Button(onClick = {
                sessionManager.setServerUrl(url.trim())
                onSaved()
            }) { Text("Lưu & Kết nối lại") }
        }
    ) {
        OutlinedButton(
            onClick = { url = SessionManager.DEFAULT_USB_URL },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Điện thoại cắm USB (127.0.0.1:8080)") }

        OutlinedButton(
            onClick = { url = SessionManager.DEFAULT_LAN_URL },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Wi-Fi LAN (10.18.250.68:8080)") }

        OutlinedButton(
            onClick = { url = SessionManager.DEFAULT_EMULATOR_URL },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Máy ảo Emulator (10.0.2.2:8080)") }

        OutlinedTextField(
            value = url,
            onValueChange = { url = it },
            label = { Text("URL tùy chỉnh") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

data class ChatMsg(val fromUser: Boolean, val text: String, val quickReplies: List<String> = emptyList())

private fun Modifier.chatbotPulseRipple(progressState: State<Float>): Modifier =
    drawWithCache {
        val stroke = Stroke(width = ChatbotPulsePolicy.STROKE_WIDTH_DP.dp.toPx())
        onDrawBehind {
            val baseRadius = size.minDimension / 2f
            if (baseRadius <= 0f) return@onDrawBehind
            val masterProgress = progressState.value
            for (ringIndex in 0 until ChatbotPulsePolicy.RING_COUNT) {
                val phase = ChatbotPulsePolicy.ringPhase(masterProgress, ringIndex)
                val alpha = ChatbotPulsePolicy.ringAlpha(phase)
                if (alpha > 0.005f) {
                    val scale = ChatbotPulsePolicy.ringScale(phase)
                    drawCircle(
                        color = ChatbotPulsePolicy.RingColor.copy(alpha = alpha),
                        radius = baseRadius * scale,
                        center = center,
                        style = stroke
                    )
                }
            }
        }
    }

@Composable
private fun rememberChatbotPulseSystemReady(): Boolean {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    fun readDurationScale(): Float = runCatching {
        Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f
        )
    }.getOrDefault(1f)

    var isForeground by remember(lifecycleOwner) {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
    }
    var animatorDurationScale by remember(context) {
        mutableFloatStateOf(readDurationScale())
    }

    DisposableEffect(lifecycleOwner, context) {
        val lifecycleObserver = LifecycleEventObserver { _, _ ->
            isForeground = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
            animatorDurationScale = readDurationScale()
        }
        val settingsObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                animatorDurationScale = readDurationScale()
            }
        }
        lifecycleOwner.lifecycle.addObserver(lifecycleObserver)
        runCatching {
            context.contentResolver.registerContentObserver(
                Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE),
                false,
                settingsObserver
            )
        }
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(lifecycleObserver)
            runCatching { context.contentResolver.unregisterContentObserver(settingsObserver) }
        }
    }

    return isForeground && animatorDurationScale > 0f
}

/**
 * Nút Chatbox AI giữ nguyên kích thước, màu sắc và biểu tượng hiện tại,
 * bổ sung hiệu ứng 3 vòng tròn đồng tâm lan tỏa phía sau tương tự Customer Web.
 */
@Composable
fun ChatbotFloatingButton(
    onClick: () -> Unit,
    showChatbot: Boolean,
    isArActive: Boolean,
    modifier: Modifier = Modifier
) {
    val systemReady = rememberChatbotPulseSystemReady()
    val pulseActive = ChatbotPulsePolicy.shouldAnimate(
        showFloatingActions = true,
        showChatbot = showChatbot,
        isArActive = isArActive,
        isAppForeground = systemReady,
        animatorDurationScale = if (systemReady) 1f else 0f
    )

    val pulseModifier = if (pulseActive) {
        val infiniteTransition = rememberInfiniteTransition(label = "chatbot_pulse_transition")
        val progressState = infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = ChatbotPulsePolicy.DURATION_MS,
                    easing = LinearEasing
                ),
                repeatMode = RepeatMode.Restart
            ),
            label = "chatbot_pulse_progress"
        )
        Modifier.chatbotPulseRipple(progressState = progressState)
    } else {
        Modifier
    }

    Box(
        modifier = modifier.then(pulseModifier),
        contentAlignment = Alignment.Center
    ) {
        FloatingActionButton(
            onClick = onClick,
            shape = CircleShape,
            modifier = Modifier.size(56.dp),
            containerColor = TmBlue,
            contentColor = Color.White
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            colors = listOf(Color(0xFF2563EB), Color(0xFF06B6D4))
                        )
                    )
                    .padding(2.dp)
                    .clip(CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.hutech_robot_chat),
                    contentDescription = "TravelMate AI",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChatbotDialog(
    visible: Boolean = true,
    api: TravelMateApi,
    onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var input by remember { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    val messages = remember {
        mutableStateListOf(
            ChatMsg(
                false,
                "Xin chào! Tôi là Trợ lý TravelMate AI. Bạn muốn tìm phòng, đặt Tour/Combo, xem voucher hay gợi ý lịch trình?",
                listOf("Tìm tour Đà Lạt", "Combo Đà Lạt Nha Trang", "Có 3 triệu đi Đà Lạt", "Tìm khách sạn Đà Lạt")
            )
        )
    }

    fun stripHtml(raw: String): String =
        raw.replace(Regex("<br\\s*/?>", RegexOption.IGNORE_CASE), "\n")
            .replace(Regex("</p>|</li>", RegexOption.IGNORE_CASE), "\n")
            .replace(Regex("<[^>]+>"), "")
            .replace("&nbsp;", " ")
            .trim()

    fun send(text: String) {
        val clean = text.trim()
        if (clean.isEmpty() || sending) return
        messages.add(ChatMsg(true, clean))
        input = ""
        sending = true
        scope.launch {
            try {
                val res = api.chat(ChatbotRequest(clean))
                messages.add(
                    ChatMsg(
                        false,
                        stripHtml(res.reply ?: "Xin lỗi, tôi chưa hiểu câu hỏi này."),
                        res.quickReplies
                    )
                )
            } catch (e: Exception) {
                messages.add(ChatMsg(false, "Lỗi kết nối trợ lý AI: ${e.message}"))
            } finally {
                sending = false
            }
        }
    }

    WorkspaceModal(
        visible = visible,
        title = "Trợ lý TravelMate AI",
        subtitle = "Hỗ trợ gợi ý phòng, lịch trình & voucher",
        headerIcon = {
            Icon(Icons.Default.SmartToy, contentDescription = null, tint = TmBlue)
        },
        scrollableBody = false,
        onDismissRequest = onDismiss,
        footer = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    placeholder = { Text("Hỏi phòng, voucher, du lịch...") },
                    modifier = Modifier.weight(1f),
                    singleLine = true
                )
                IconButton(onClick = { send(input) }, enabled = !sending) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Gửi", tint = TmBlue)
                }
            }
        }
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 380.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(messages) { m ->
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = if (m.fromUser) Alignment.End else Alignment.Start
                ) {
                    Surface(
                        color = if (m.fromUser) TmBlue else Color(0xFFF1F5F9),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text(
                            m.text,
                            color = if (m.fromUser) Color.White else TmSlate,
                            modifier = Modifier.padding(10.dp),
                            fontSize = 13.sp
                        )
                    }
                    if (!m.fromUser && m.quickReplies.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(top = 4.dp)
                        ) {
                            m.quickReplies.forEach { qr ->
                                AssistChip(
                                    onClick = { send(qr) },
                                    label = { Text(qr, fontSize = 11.sp) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
