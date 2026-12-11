package com.travelmate.android.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.travelmate.android.data.local.SessionManager
import com.travelmate.android.data.model.TravelPageResponse
import com.travelmate.android.data.model.TravelPostDto
import com.travelmate.android.data.remote.ApiClient
import com.travelmate.android.data.remote.TravelMateApi
import com.travelmate.android.ui.components.WorkspaceModal
import com.travelmate.android.ui.theme.TmBlue
import com.travelmate.android.ui.theme.TmMuted
import kotlinx.coroutines.launch

@Composable
fun TravelScreen(
    api: TravelMateApi,
    sessionManager: SessionManager,
    onSearchDestination: (String) -> Unit,
    onOpenTours: (String) -> Unit = {},
    onOpenTourDetail: (Long) -> Unit = {}
) {
    var keyword by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }
    var data by remember { mutableStateOf<TravelPageResponse?>(null) }
    var loading by remember { mutableStateOf(true) }
    var selectedPost by remember { mutableStateOf<TravelPostDto?>(null) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    fun load(dest: String = "") {
        scope.launch {
            loading = true
            runCatching { api.getTravel(dest) }
                .onSuccess { if (it.success) data = it.data }
            loading = false
        }
    }

    LaunchedEffect(Unit) { load() }

    val posts = if (data?.destinationMode == true) {
        data?.destinationPosts ?: emptyList()
    } else {
        (data?.guidePosts ?: emptyList()) + (data?.attractionPosts ?: emptyList()) + (data?.essentialPosts ?: emptyList())
    }

    Column(modifier = Modifier.fillMaxSize().background(Color(0xFFF8FAFC))) {
        Column(modifier = Modifier.background(Color.White).padding(16.dp)) {
            Text("Cẩm nang & Gợi ý du lịch", fontWeight = FontWeight.ExtraBold, fontSize = 19.sp)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = keyword,
                    onValueChange = { keyword = it },
                    placeholder = { Text("Đà Lạt, Nha Trang...") },
                    modifier = Modifier.weight(1f),
                    singleLine = true
                )
                Button(onClick = { load(keyword.trim()) }, colors = ButtonDefaults.buttonColors(containerColor = TmBlue)) {
                    Text("Lọc")
                }
            }
        }

        if (loading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = TmBlue)
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(posts) { post ->
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        modifier = Modifier.fillMaxWidth().clickable { selectedPost = post }
                    ) {
                        Column {
                            AsyncImage(
                                model = ApiClient.resolveImageUrl(
                                    sessionManager,
                                    post.thumbnailUrl ?: "/assets/images/travel-posts/da-lat-guide.jpg"
                                ),
                                contentDescription = post.title,
                                modifier = Modifier.fillMaxWidth().height(160.dp),
                                contentScale = ContentScale.Crop
                            )
                            Column(modifier = Modifier.padding(14.dp)) {
                                Surface(color = Color(0xFFEFF6FF), shape = RoundedCornerShape(50)) {
                                    Text(
                                        post.categoryDisplay ?: post.category ?: "Cẩm nang",
                                        color = TmBlue,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(post.title, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                Text(post.summary ?: "", color = TmMuted, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                post.destinationName?.let {
                                    Spacer(Modifier.height(4.dp))
                                    Text("📍 $it", fontSize = 12.sp, color = TmBlue, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    var lastPost by remember { mutableStateOf<TravelPostDto?>(null) }
    selectedPost?.let { lastPost = it }
    lastPost?.let { post ->
        WorkspaceModal(
            visible = selectedPost != null,
            title = post.title,
            subtitle = post.destinationName?.let { "Điểm đến: $it" } ?: (post.categoryDisplay ?: "Cẩm nang du lịch"),
            onDismissRequest = { selectedPost = null },
            footer = {
                TextButton(onClick = { selectedPost = null }) { Text("Đóng") }
                if (!post.sourceUrl.isNullOrBlank()) {
                    Button(onClick = {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(post.sourceUrl)))
                    }) { Text("Đọc nguồn") }
                }
            }
        ) {
            AsyncImage(
                model = ApiClient.resolveImageUrl(sessionManager, post.thumbnailUrl ?: "/assets/images/travel-posts/da-lat-guide.jpg"),
                contentDescription = null,
                modifier = Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(12.dp)),
                contentScale = ContentScale.Crop
            )
            post.summary?.let { Text(it, fontWeight = FontWeight.SemiBold, fontSize = 13.sp) }
            post.content?.let { Text(it, fontSize = 13.sp, color = Color(0xFF475569)) }
            post.destinationName?.let { dest ->
                OutlinedButton(
                    onClick = {
                        selectedPost = null
                        onSearchDestination(dest)
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Tìm phòng tại $dest") }
                Spacer(Modifier.height(6.dp))
                Button(
                    onClick = {
                        selectedPost = null
                        onOpenTours(dest)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = TmBlue),
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Khám phá Tour tại $dest") }
            }
        }
    }
}
