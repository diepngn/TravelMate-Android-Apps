package com.travelmate.android.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.travelmate.android.data.local.SessionManager
import com.travelmate.android.data.model.ChatbotRequest
import com.travelmate.android.data.remote.TravelMateApi
import com.travelmate.android.ui.theme.TmBlue
import com.travelmate.android.ui.theme.TmBlueDark
import com.travelmate.android.ui.theme.TmSlate
import com.travelmate.android.ui.theme.TmYellow
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.Locale

fun formatVnd(amount: Double?): String {
    val valNum = amount ?: 0.0
    val formatted = NumberFormat.getNumberInstance(Locale("vi", "VN")).format(valNum.toLong())
    return "$formatted VND"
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
    sessionManager: SessionManager,
    onDismiss: () -> Unit,
    onSaved: () -> Unit
) {
    var url by remember { mutableStateOf(sessionManager.getServerUrl()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.Settings, contentDescription = null) },
        title = { Text("Kết nối Backend Spring Boot") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Chọn chế độ kết nối phù hợp với thiết bị của bạn:", fontSize = 13.sp)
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
        },
        confirmButton = {
            Button(onClick = {
                sessionManager.setServerUrl(url.trim())
                onSaved()
            }) { Text("Lưu & Kết nối lại") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Đóng") }
        }
    )
}

data class ChatMsg(val fromUser: Boolean, val text: String, val quickReplies: List<String> = emptyList())

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChatbotDialog(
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
                "Xin chào! Tôi là Trợ lý TravelMate AI. Bạn muốn tìm phòng, xem voucher hay gợi ý lịch trình?",
                listOf("Tìm khách sạn Đà Lạt", "Voucher đang có", "Có 3 triệu đi Đà Lạt")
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

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            tonalElevation = 6.dp,
            modifier = Modifier.fillMaxWidth().heightIn(max = 560.dp)
        ) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(TmBlueDark)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Trợ lý TravelMate AI", color = Color.White, fontWeight = FontWeight.Bold)
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Đóng", tint = Color.White)
                    }
                }

                LazyColumn(
                    modifier = Modifier.weight(1f).padding(12.dp),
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

                Row(
                    modifier = Modifier.fillMaxWidth().padding(10.dp),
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
                        Icon(Icons.Default.Send, contentDescription = "Gửi", tint = TmBlue)
                    }
                }
            }
        }
    }
}
