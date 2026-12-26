package com.travelmate.android.ui.screens.account

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.travelmate.android.data.local.SessionManager
import com.travelmate.android.data.model.UpdateProfileRequest
import com.travelmate.android.data.model.UserSummary
import com.travelmate.android.data.remote.ApiClient
import com.travelmate.android.data.remote.TravelMateApi
import com.travelmate.android.ui.components.account.AccountAvatarBadge
import com.travelmate.android.ui.components.account.AccountPolicy
import com.travelmate.android.ui.components.account.AccountTopBar
import com.travelmate.android.ui.components.account.AvatarImageHelper
import com.travelmate.android.ui.components.account.AvatarPickerPreviewDialog
import com.travelmate.android.ui.components.account.PreparedAvatarUpload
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
import com.travelmate.android.ui.theme.TravelMateTheme
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

private enum class ProfileEditSheet {
    NONE,
    FULL_NAME,
    EMAIL_INFO,
    PHONE,
    GENDER
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PersonalProfileScreen(
    api: TravelMateApi,
    sessionManager: SessionManager,
    onBack: () -> Unit,
    onUserUpdated: () -> Unit = {},
    onOpenLogin: () -> Unit = {},
    onOpenSupport: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var user by remember { mutableStateOf(sessionManager.getUser()) }
    var activeSheet by remember { mutableStateOf(ProfileEditSheet.NONE) }
    var showDatePicker by remember { mutableStateOf(false) }

    var showAvatarModal by remember { mutableStateOf(false) }
    var preparedAvatar by remember { mutableStateOf<PreparedAvatarUpload?>(null) }
    var avatarUploading by remember { mutableStateOf(false) }
    var avatarError by remember { mutableStateOf<String?>(null) }

    var nameInput by remember { mutableStateOf("") }
    var phoneInput by remember { mutableStateOf("") }
    var fieldError by remember { mutableStateOf<String?>(null) }
    var savingField by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (sessionManager.getToken() != null) {
            runCatching { api.getMe() }.onSuccess { res ->
                if (res.success && res.data != null) {
                    sessionManager.updateUser(res.data)
                    user = res.data
                    onUserUpdated()
                }
            }
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            AvatarImageHelper.prepareSquareAvatar(context, uri)
                .onSuccess { prepared ->
                    preparedAvatar = prepared
                    avatarError = null
                    showAvatarModal = true
                }
                .onFailure { ex ->
                    Toast.makeText(
                        context,
                        ex.message ?: "Không thể xử lý ảnh đã chọn.",
                        Toast.LENGTH_SHORT
                    ).show()
                }
        }
    }

    fun submitProfilePatch(
        request: UpdateProfileRequest,
        successMessage: String,
        onComplete: () -> Unit = {}
    ) {
        if (savingField) return
        scope.launch {
            savingField = true
            fieldError = null
            runCatching { api.updateProfile(request) }
                .onSuccess { res ->
                    if (res.success && res.data != null) {
                        sessionManager.updateUser(res.data)
                        user = res.data
                        onUserUpdated()
                        activeSheet = ProfileEditSheet.NONE
                        showDatePicker = false
                        onComplete()
                        snackbarHostState.showSnackbar(successMessage)
                    } else {
                        fieldError = res.message ?: "Không thể cập nhật hồ sơ."
                    }
                }
                .onFailure { ex ->
                    fieldError = parseApiErrorMessage(ex, "Không thể cập nhật hồ sơ.")
                }
            savingField = false
        }
    }

    val currentUser = user
    if (currentUser == null) {
        Scaffold(
            containerColor = TmPageBg,
            topBar = { AccountTopBar(title = "Hồ sơ của tôi", onBack = onBack) }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = "Đăng nhập để xem và chỉnh sửa hồ sơ cá nhân.",
                    color = TmMuted,
                    fontSize = 14.sp
                )
                Spacer(Modifier.height(14.dp))
                Button(
                    onClick = onOpenLogin,
                    colors = ButtonDefaults.buttonColors(containerColor = TmPrimaryButton),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Đăng nhập", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        }
        return
    }

    val resolvedAvatar = remember(currentUser.avatarUrl, sessionManager) {
        currentUser.avatarUrl?.trim()?.takeIf { it.isNotEmpty() }
            ?.let { ApiClient.resolveImageUrl(sessionManager, it) }
    }

    PersonalProfileContent(
        user = currentUser,
        resolvedAvatarUrl = resolvedAvatar,
        snackbarHostState = snackbarHostState,
        onBack = onBack,
        onChangeAvatarClick = {
            avatarError = null
            showAvatarModal = true
        },
        onEditName = {
            nameInput = currentUser.fullName
            fieldError = null
            activeSheet = ProfileEditSheet.FULL_NAME
        },
        onClickEmail = {
            fieldError = null
            activeSheet = ProfileEditSheet.EMAIL_INFO
        },
        onEditPhone = {
            phoneInput = currentUser.phone.orEmpty()
            fieldError = null
            activeSheet = ProfileEditSheet.PHONE
        },
        onEditDob = {
            fieldError = null
            showDatePicker = true
        },
        onEditGender = {
            fieldError = null
            activeSheet = ProfileEditSheet.GENDER
        }
    )

    if (showAvatarModal) {
        AvatarPickerPreviewDialog(
            previewBitmap = preparedAvatar?.previewBitmap,
            hasExistingAvatar = !currentUser.avatarUrl.isNullOrBlank(),
            uploading = avatarUploading,
            errorMessage = avatarError,
            onPickAnother = {
                photoPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            onConfirmUpload = {
                val upload = preparedAvatar ?: return@AvatarPickerPreviewDialog
                scope.launch {
                    avatarUploading = true
                    avatarError = null
                    runCatching { api.uploadAvatar(upload.multipartPart) }
                        .onSuccess { res ->
                            if (res.success && res.data != null) {
                                sessionManager.updateUser(res.data)
                                user = res.data
                                onUserUpdated()
                                preparedAvatar = null
                                showAvatarModal = false
                                snackbarHostState.showSnackbar("Đã cập nhật ảnh đại diện")
                            } else {
                                avatarError = res.message ?: "Không thể lưu ảnh đại diện."
                            }
                        }
                        .onFailure { ex ->
                            avatarError = parseApiErrorMessage(ex, "Không thể tải ảnh lên máy chủ.")
                        }
                    avatarUploading = false
                }
            },
            onRemoveExisting = {
                scope.launch {
                    avatarUploading = true
                    avatarError = null
                    runCatching { api.deleteAvatar() }
                        .onSuccess { res ->
                            if (res.success && res.data != null) {
                                sessionManager.updateUser(res.data)
                                user = res.data
                                onUserUpdated()
                                showAvatarModal = false
                                snackbarHostState.showSnackbar("Đã gỡ ảnh đại diện")
                            } else {
                                avatarError = res.message ?: "Không thể gỡ ảnh đại diện."
                            }
                        }
                        .onFailure { ex ->
                            avatarError = parseApiErrorMessage(ex, "Không thể gỡ ảnh đại diện.")
                        }
                    avatarUploading = false
                }
            },
            onDismiss = {
                preparedAvatar = null
                avatarError = null
                showAvatarModal = false
            }
        )
    }

    if (activeSheet != ProfileEditSheet.NONE) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { if (!savingField) activeSheet = ProfileEditSheet.NONE },
            sheetState = sheetState,
            containerColor = Color.White,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (activeSheet) {
                    ProfileEditSheet.FULL_NAME -> {
                        Text(
                            text = "Cập nhật họ và tên",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = TmTextPrimary
                        )
                        OutlinedTextField(
                            value = nameInput,
                            onValueChange = {
                                nameInput = it
                                fieldError = AccountPolicy.validateFullName(it)
                            },
                            label = { Text("Họ và tên") },
                            singleLine = true,
                            isError = fieldError != null,
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (fieldError != null) {
                            Text(fieldError!!, color = TmError, fontSize = 12.5.sp)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            TextButton(
                                onClick = { activeSheet = ProfileEditSheet.NONE },
                                enabled = !savingField,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Text("Hủy", color = TmMuted)
                            }
                            Button(
                                onClick = {
                                    val err = AccountPolicy.validateFullName(nameInput)
                                    if (err != null) {
                                        fieldError = err
                                    } else {
                                        submitProfilePatch(
                                            UpdateProfileRequest(fullName = nameInput.trim()),
                                            "Đã cập nhật họ và tên"
                                        )
                                    }
                                },
                                enabled = !savingField,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = TmPrimaryButton),
                                modifier = Modifier
                                    .weight(1.4f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Text(
                                    if (savingField) "Đang lưu..." else "Lưu thay đổi",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    ProfileEditSheet.EMAIL_INFO -> {
                        Text(
                            text = "Địa chỉ email đăng nhập",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = TmTextPrimary
                        )
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = TmIceBlue,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = currentUser.email,
                                color = TmNavy,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                        Text(
                            text = "Email đăng nhập là định danh tài khoản và dùng để tra cứu chứng từ đặt phòng/Tour nên hiện chưa hỗ trợ tự thay đổi trên ứng dụng. Vui lòng liên hệ Trung tâm hỗ trợ nếu cần cập nhật.",
                            fontSize = 13.5.sp,
                            color = TmMuted,
                            lineHeight = 20.sp
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            TextButton(
                                onClick = { activeSheet = ProfileEditSheet.NONE },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Text("Đóng", color = TmMuted)
                            }
                            Button(
                                onClick = {
                                    activeSheet = ProfileEditSheet.NONE
                                    onOpenSupport()
                                },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = TmPrimaryButton),
                                modifier = Modifier
                                    .weight(1.4f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Text("Liên hệ hỗ trợ", color = Color.White, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    ProfileEditSheet.PHONE -> {
                        Text(
                            text = "Cập nhật số điện thoại",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = TmTextPrimary
                        )
                        OutlinedTextField(
                            value = phoneInput,
                            onValueChange = {
                                phoneInput = it
                                fieldError = AccountPolicy.validatePhone(it)
                            },
                            label = { Text("Số điện thoại liên hệ") },
                            placeholder = { Text("Ví dụ: 0912345678") },
                            singleLine = true,
                            isError = fieldError != null,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (fieldError != null) {
                            Text(fieldError!!, color = TmError, fontSize = 12.5.sp)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            TextButton(
                                onClick = { activeSheet = ProfileEditSheet.NONE },
                                enabled = !savingField,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Text("Hủy", color = TmMuted)
                            }
                            Button(
                                onClick = {
                                    val err = AccountPolicy.validatePhone(phoneInput)
                                    if (err != null) {
                                        fieldError = err
                                    } else {
                                        submitProfilePatch(
                                            UpdateProfileRequest(phone = phoneInput.trim()),
                                            if (phoneInput.isBlank()) "Đã xóa số điện thoại" else "Đã cập nhật số điện thoại"
                                        )
                                    }
                                },
                                enabled = !savingField,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = TmPrimaryButton),
                                modifier = Modifier
                                    .weight(1.4f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Text(
                                    if (savingField) "Đang lưu..." else "Lưu thay đổi",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    ProfileEditSheet.GENDER -> {
                        Text(
                            text = "Chọn giới tính",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = TmTextPrimary
                        )
                        AccountPolicy.genderOptions.forEach { (code, label) ->
                            val selected = currentUser.gender.equals(code, ignoreCase = true)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 50.dp)
                                    .clickable(enabled = !savingField) {
                                        submitProfilePatch(
                                            UpdateProfileRequest(gender = code),
                                            "Đã cập nhật giới tính"
                                        )
                                    }
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = selected,
                                    onClick = null,
                                    colors = RadioButtonDefaults.colors(selectedColor = TmPrimaryButton)
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = label,
                                    fontSize = 15.sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    color = TmTextPrimary
                                )
                            }
                        }
                        if (!currentUser.gender.isNullOrBlank()) {
                            TextButton(
                                onClick = {
                                    submitProfilePatch(
                                        UpdateProfileRequest(gender = ""),
                                        "Đã xóa thông tin giới tính"
                                    )
                                },
                                enabled = !savingField,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                            ) {
                                Text("Bỏ chọn giới tính", color = TmMuted)
                            }
                        }
                        if (fieldError != null) {
                            Text(fieldError!!, color = TmError, fontSize = 12.5.sp)
                        }
                    }

                    ProfileEditSheet.NONE -> Unit
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }

    if (showDatePicker) {
        val initialMillis = remember(currentUser.dateOfBirth) {
            currentUser.dateOfBirth?.trim()?.takeIf { it.isNotEmpty() }?.let { raw ->
                runCatching {
                    LocalDate.parse(raw.take(10)).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
                }.getOrNull()
            }
        }
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = initialMillis,
            yearRange = 1900..LocalDate.now().year,
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean {
                    val picked = Instant.ofEpochMilli(utcTimeMillis).atZone(ZoneOffset.UTC).toLocalDate()
                    val today = LocalDate.now()
                    return !picked.isAfter(today) && picked.year >= 1900
                }

                override fun isSelectableYear(year: Int): Boolean {
                    return year in 1900..LocalDate.now().year
                }
            }
        )

        DatePickerDialog(
            onDismissRequest = { if (!savingField) showDatePicker = false },
            confirmButton = {
                Button(
                    onClick = {
                        val millis = datePickerState.selectedDateMillis
                        if (millis == null) {
                            showDatePicker = false
                        } else {
                            val selectedIso = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate().toString()
                            submitProfilePatch(
                                UpdateProfileRequest(dateOfBirth = selectedIso),
                                "Đã cập nhật ngày sinh"
                            )
                        }
                    },
                    enabled = !savingField,
                    colors = ButtonDefaults.buttonColors(containerColor = TmPrimaryButton),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(if (savingField) "Đang lưu..." else "Lưu", color = Color.White)
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (!currentUser.dateOfBirth.isNullOrBlank()) {
                        TextButton(
                            onClick = {
                                submitProfilePatch(
                                    UpdateProfileRequest(clearDateOfBirth = true),
                                    "Đã xóa ngày sinh"
                                )
                            },
                            enabled = !savingField,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Xóa", color = TmError)
                        }
                    }
                    TextButton(
                        onClick = { showDatePicker = false },
                        enabled = !savingField,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Hủy", color = TmMuted)
                    }
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

@Composable
fun PersonalProfileContent(
    user: UserSummary,
    resolvedAvatarUrl: String?,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
    onChangeAvatarClick: () -> Unit,
    onEditName: () -> Unit,
    onClickEmail: () -> Unit,
    onEditPhone: () -> Unit,
    onEditDob: () -> Unit,
    onEditGender: () -> Unit
) {
    Scaffold(
        containerColor = TmPageBg,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = { AccountTopBar(title = "Hồ sơ của tôi", onBack = onBack) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AccountAvatarBadge(
                    fullName = user.fullName,
                    avatarUrl = resolvedAvatarUrl,
                    sizeDp = 88,
                    onClick = onChangeAvatarClick
                )
                TextButton(
                    onClick = onChangeAvatarClick,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(
                        text = "Đổi ảnh đại diện",
                        color = TmPrimaryButton,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color.White,
                border = BorderStroke(1.dp, TmBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    ProfileFieldRow(
                        label = "Họ và tên",
                        value = user.fullName,
                        onClick = onEditName
                    )
                    HorizontalDivider(thickness = 1.dp, color = TmBorder, modifier = Modifier.padding(horizontal = 16.dp))
                    ProfileFieldRow(
                        label = "Địa chỉ email",
                        value = user.email,
                        isLocked = true,
                        onClick = onClickEmail
                    )
                    HorizontalDivider(thickness = 1.dp, color = TmBorder, modifier = Modifier.padding(horizontal = 16.dp))
                    ProfileFieldRow(
                        label = "Số điện thoại",
                        value = user.phone?.takeIf { it.isNotBlank() } ?: "Chưa cập nhật",
                        isPlaceholder = user.phone.isNullOrBlank(),
                        onClick = onEditPhone
                    )
                    HorizontalDivider(thickness = 1.dp, color = TmBorder, modifier = Modifier.padding(horizontal = 16.dp))
                    ProfileFieldRow(
                        label = "Ngày sinh",
                        value = AccountPolicy.formatDobDisplay(user.dateOfBirth),
                        isPlaceholder = user.dateOfBirth.isNullOrBlank(),
                        onClick = onEditDob
                    )
                    HorizontalDivider(thickness = 1.dp, color = TmBorder, modifier = Modifier.padding(horizontal = 16.dp))
                    ProfileFieldRow(
                        label = "Giới tính",
                        value = AccountPolicy.genderDisplayLabel(user.gender),
                        isPlaceholder = user.gender.isNullOrBlank(),
                        onClick = onEditGender
                    )
                }
            }
        }
    }
}

@Composable
private fun ProfileFieldRow(
    label: String,
    value: String,
    onClick: () -> Unit,
    isPlaceholder: Boolean = false,
    isLocked: Boolean = false
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                fontSize = 12.5.sp,
                color = TmMuted,
                maxLines = 1
            )
            Text(
                text = value,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (isPlaceholder) TmMuted else TmTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(8.dp))
        if (isLocked) {
            Icon(
                imageVector = Icons.Default.Lock,
                contentDescription = "Cố định",
                tint = TmMuted,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(4.dp))
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = TmMuted,
            modifier = Modifier.size(19.dp)
        )
    }
}

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun PersonalProfilePreview() {
    TravelMateTheme {
        PersonalProfileContent(
            user = UserSummary(
                id = 1L,
                email = "user@travelmate.vn",
                fullName = "Nguyễn Văn An",
                phone = "0912345678",
                avatarUrl = null,
                role = "USER",
                status = "ACTIVE",
                dateOfBirth = null,
                gender = null
            ),
            resolvedAvatarUrl = null,
            snackbarHostState = remember { SnackbarHostState() },
            onBack = {},
            onChangeAvatarClick = {},
            onEditName = {},
            onClickEmail = {},
            onEditPhone = {},
            onEditDob = {},
            onEditGender = {}
        )
    }
}
