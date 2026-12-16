package com.travelmate.android.ui.screens.account

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.travelmate.android.data.model.AmenityPreferenceOptionDto
import com.travelmate.android.data.model.PreferenceOptionDto
import com.travelmate.android.data.model.TravelPreferencesResponse
import com.travelmate.android.data.model.UpdateTravelPreferencesRequest
import com.travelmate.android.data.remote.TravelMateApi
import com.travelmate.android.ui.components.account.AccountTopBar
import com.travelmate.android.ui.components.account.parseApiErrorMessage
import com.travelmate.android.ui.theme.TmBorder
import com.travelmate.android.ui.theme.TmError
import com.travelmate.android.ui.theme.TmHeroBlue
import com.travelmate.android.ui.theme.TmIceBlue
import com.travelmate.android.ui.theme.TmMuted
import com.travelmate.android.ui.theme.TmNavy
import com.travelmate.android.ui.theme.TmPageBg
import com.travelmate.android.ui.theme.TmPrimaryButton
import com.travelmate.android.ui.theme.TmTextPrimary
import com.travelmate.android.ui.theme.TmYellow
import com.travelmate.android.ui.theme.TravelMateTheme
import kotlinx.coroutines.launch

@Composable
fun TravelPreferencesScreen(
    api: TravelMateApi,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var loading by remember { mutableStateOf(true) }
    var saving by remember { mutableStateOf(false) }
    var loadError by remember { mutableStateOf<String?>(null) }

    var catalog by remember { mutableStateOf(TravelPreferencesResponse()) }
    var selectedStars by remember { mutableStateOf<Set<Int>>(emptySet()) }
    var selectedStyles by remember { mutableStateOf<Set<String>>(emptySet()) }
    var selectedPropertyTypes by remember { mutableStateOf<Set<String>>(emptySet()) }
    var selectedCompanions by remember { mutableStateOf<Set<String>>(emptySet()) }
    var selectedAmenityIds by remember { mutableStateOf<Set<Long>>(emptySet()) }

    fun applyResponse(data: TravelPreferencesResponse) {
        catalog = data
        selectedStars = data.selectedStarRatings.toSet()
        selectedStyles = data.selectedTravelStyles.toSet()
        selectedPropertyTypes = data.selectedPropertyTypes.toSet()
        selectedCompanions = data.selectedCompanions.toSet()
        selectedAmenityIds = data.selectedAmenityIds.toSet()
    }

    fun loadPreferences() {
        scope.launch {
            loading = true
            loadError = null
            runCatching { api.getTravelPreferences() }
                .onSuccess { res ->
                    if (res.success && res.data != null) {
                        applyResponse(res.data)
                    } else {
                        loadError = res.message ?: "Không thể tải sở thích du lịch."
                    }
                }
                .onFailure { ex ->
                    loadError = parseApiErrorMessage(ex, "Không thể tải sở thích du lịch.")
                }
            loading = false
        }
    }

    LaunchedEffect(Unit) {
        loadPreferences()
    }

    TravelPreferencesContent(
        loading = loading,
        saving = saving,
        loadError = loadError,
        availableStars = catalog.availableStarRatings.ifEmpty { listOf(1, 2, 3, 4, 5) },
        availableStyles = catalog.availableTravelStyles,
        availablePropertyTypes = catalog.availablePropertyTypes,
        availableCompanions = catalog.availableCompanions,
        availableAmenities = catalog.availableAmenities,
        selectedStars = selectedStars,
        selectedStyles = selectedStyles,
        selectedPropertyTypes = selectedPropertyTypes,
        selectedCompanions = selectedCompanions,
        selectedAmenityIds = selectedAmenityIds,
        snackbarHostState = snackbarHostState,
        onBack = onBack,
        onRetry = { loadPreferences() },
        onToggleStar = { star ->
            selectedStars = if (star in selectedStars) selectedStars - star else selectedStars + star
        },
        onToggleStyle = { code ->
            selectedStyles = if (code in selectedStyles) selectedStyles - code else selectedStyles + code
        },
        onTogglePropertyType = { code ->
            selectedPropertyTypes = if (code in selectedPropertyTypes) selectedPropertyTypes - code else selectedPropertyTypes + code
        },
        onToggleCompanion = { code ->
            selectedCompanions = if (code in selectedCompanions) selectedCompanions - code else selectedCompanions + code
        },
        onToggleAmenity = { id ->
            selectedAmenityIds = if (id in selectedAmenityIds) selectedAmenityIds - id else selectedAmenityIds + id
        },
        onReset = {
            if (saving) return@TravelPreferencesContent
            scope.launch {
                saving = true
                runCatching { api.clearTravelPreferences() }
                    .onSuccess { res ->
                        if (res.success && res.data != null) {
                            applyResponse(res.data)
                            snackbarHostState.showSnackbar("Đã đặt lại sở thích du lịch")
                        } else {
                            snackbarHostState.showSnackbar(res.message ?: "Không thể đặt lại sở thích.")
                        }
                    }
                    .onFailure { ex ->
                        snackbarHostState.showSnackbar(parseApiErrorMessage(ex, "Không thể đặt lại sở thích."))
                    }
                saving = false
            }
        },
        onSave = {
            if (saving) return@TravelPreferencesContent
            scope.launch {
                saving = true
                runCatching {
                    api.saveTravelPreferences(
                        UpdateTravelPreferencesRequest(
                            starRatings = selectedStars.sorted(),
                            travelStyles = selectedStyles.toList(),
                            propertyTypes = selectedPropertyTypes.toList(),
                            companions = selectedCompanions.toList(),
                            amenityIds = selectedAmenityIds.sorted()
                        )
                    )
                }.onSuccess { res ->
                    if (res.success && res.data != null) {
                        applyResponse(res.data)
                        snackbarHostState.showSnackbar("Đã lưu sở thích du lịch")
                    } else {
                        snackbarHostState.showSnackbar(res.message ?: "Không thể lưu sở thích.")
                    }
                }.onFailure { ex ->
                    snackbarHostState.showSnackbar(parseApiErrorMessage(ex, "Không thể lưu sở thích."))
                }
                saving = false
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TravelPreferencesContent(
    loading: Boolean,
    saving: Boolean,
    loadError: String?,
    availableStars: List<Int>,
    availableStyles: List<PreferenceOptionDto>,
    availablePropertyTypes: List<PreferenceOptionDto>,
    availableCompanions: List<PreferenceOptionDto>,
    availableAmenities: List<AmenityPreferenceOptionDto>,
    selectedStars: Set<Int>,
    selectedStyles: Set<String>,
    selectedPropertyTypes: Set<String>,
    selectedCompanions: Set<String>,
    selectedAmenityIds: Set<Long>,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onToggleStar: (Int) -> Unit,
    onToggleStyle: (String) -> Unit,
    onTogglePropertyType: (String) -> Unit,
    onToggleCompanion: (String) -> Unit,
    onToggleAmenity: (Long) -> Unit,
    onReset: () -> Unit,
    onSave: () -> Unit
) {
    Scaffold(
        containerColor = TmPageBg,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            AccountTopBar(title = "Sở thích du lịch", onBack = onBack)
        },
        bottomBar = {
            if (!loading && loadError == null) {
                Surface(
                    color = Color.White,
                    shadowElevation = 6.dp
                ) {
                    Column {
                        HorizontalDivider(thickness = 1.dp, color = TmBorder)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = onReset,
                                enabled = !saving,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, TmBorder),
                                modifier = Modifier
                                    .weight(0.38f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Text(
                                    text = "Đặt lại",
                                    color = TmTextPrimary,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp,
                                    maxLines = 1
                                )
                            }

                            Button(
                                onClick = onSave,
                                enabled = !saving,
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = TmPrimaryButton,
                                    contentColor = Color.White
                                ),
                                modifier = Modifier
                                    .weight(0.62f)
                                    .heightIn(min = 48.dp)
                            ) {
                                if (saving) {
                                    CircularProgressIndicator(
                                        color = Color.White,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(18.dp)
                                    )
                                } else {
                                    Text(
                                        text = "Lưu sở thích",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        when {
            loading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = TmHeroBlue)
                }
            }

            loadError != null -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = loadError,
                        color = TmError,
                        fontSize = 14.sp
                    )
                    Spacer(Modifier.height(14.dp))
                    Button(
                        onClick = onRetry,
                        colors = ButtonDefaults.buttonColors(containerColor = TmPrimaryButton),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Thử lại")
                    }
                }
            }

            else -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = TmIceBlue,
                        border = BorderStroke(1.dp, Color(0xFFBFDBFE))
                    ) {
                        Text(
                            text = "Chọn các tiêu chí bạn quan tâm để cá nhân hóa gợi ý lưu trú, Tour và Trợ lý AI.",
                            color = TmNavy,
                            fontSize = 13.sp,
                            lineHeight = 18.sp,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                        )
                    }

                    // 1. Hạng sao yêu thích — 5 chip đều nhau trên 1 hàng
                    PreferenceSection(title = "Hạng sao yêu thích") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            availableStars.forEach { star ->
                                val selected = star in selectedStars
                                Surface(
                                    onClick = { onToggleStar(star) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (selected) TmIceBlue else Color.White,
                                    border = BorderStroke(
                                        width = if (selected) 1.5.dp else 1.dp,
                                        color = if (selected) TmHeroBlue else TmBorder
                                    )
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = star.toString(),
                                            fontSize = 14.sp,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (selected) TmNavy else TmTextPrimary,
                                            maxLines = 1
                                        )
                                        Spacer(Modifier.width(2.dp))
                                        Icon(
                                            imageVector = Icons.Default.Star,
                                            contentDescription = "$star sao",
                                            tint = if (selected) TmYellow else TmMuted,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (availableStyles.isNotEmpty()) {
                        PreferenceSection(title = "Phong cách du lịch") {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                availableStyles.forEach { item ->
                                    PreferenceFilterChip(
                                        label = item.label,
                                        selected = item.code in selectedStyles,
                                        onClick = { onToggleStyle(item.code) }
                                    )
                                }
                            }
                        }
                    }

                    if (availablePropertyTypes.isNotEmpty()) {
                        PreferenceSection(title = "Loại hình lưu trú") {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                availablePropertyTypes.forEach { item ->
                                    PreferenceFilterChip(
                                        label = item.label,
                                        selected = item.code in selectedPropertyTypes,
                                        onClick = { onTogglePropertyType(item.code) }
                                    )
                                }
                            }
                        }
                    }

                    if (availableCompanions.isNotEmpty()) {
                        PreferenceSection(title = "Bạn thường đi cùng ai?") {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                availableCompanions.forEach { item ->
                                    PreferenceFilterChip(
                                        label = item.label,
                                        selected = item.code in selectedCompanions,
                                        onClick = { onToggleCompanion(item.code) }
                                    )
                                }
                            }
                        }
                    }

                    if (availableAmenities.isNotEmpty()) {
                        PreferenceSection(title = "Tiện ích yêu thích") {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                availableAmenities.forEach { item ->
                                    PreferenceFilterChip(
                                        label = item.name,
                                        selected = item.id in selectedAmenityIds,
                                        onClick = { onToggleAmenity(item.id) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PreferenceSection(
    title: String,
    content: @Composable () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = title,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = TmTextPrimary
        )
        content()
    }
}

@Composable
private fun PreferenceFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = Modifier.heightIn(min = 42.dp),
        shape = RoundedCornerShape(12.dp),
        color = if (selected) TmIceBlue else Color.White,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) TmHeroBlue else TmBorder
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (selected) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    tint = TmPrimaryButton,
                    modifier = Modifier.size(16.dp)
                )
            }
            Text(
                text = label,
                fontSize = 13.5.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = if (selected) TmNavy else TmTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun TravelPreferencesPreview() {
    TravelMateTheme {
        TravelPreferencesContent(
            loading = false,
            saving = false,
            loadError = null,
            availableStars = listOf(1, 2, 3, 4, 5),
            availableStyles = listOf(
                PreferenceOptionDto("NATURE", "Thiên nhiên"),
                PreferenceOptionDto("BEACH", "Biển đảo"),
                PreferenceOptionDto("RELAX", "Nghỉ dưỡng")
            ),
            availablePropertyTypes = listOf(
                PreferenceOptionDto("HOTEL", "Khách sạn"),
                PreferenceOptionDto("RESORT", "Resort")
            ),
            availableCompanions = listOf(
                PreferenceOptionDto("SOLO", "Một mình"),
                PreferenceOptionDto("FAMILY", "Gia đình")
            ),
            availableAmenities = listOf(
                AmenityPreferenceOptionDto(1L, "Hồ bơi chung"),
                AmenityPreferenceOptionDto(2L, "Bữa sáng miễn phí")
            ),
            selectedStars = setOf(4),
            selectedStyles = setOf("NATURE", "RELAX"),
            selectedPropertyTypes = setOf("RESORT"),
            selectedCompanions = emptySet(),
            selectedAmenityIds = setOf(1L),
            snackbarHostState = remember { SnackbarHostState() },
            onBack = {},
            onRetry = {},
            onToggleStar = {},
            onToggleStyle = {},
            onTogglePropertyType = {},
            onToggleCompanion = {},
            onToggleAmenity = {},
            onReset = {},
            onSave = {}
        )
    }
}
