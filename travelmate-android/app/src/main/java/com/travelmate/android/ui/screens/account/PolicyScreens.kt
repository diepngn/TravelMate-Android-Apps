package com.travelmate.android.ui.screens.account

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.ConfirmationNumber
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Hotel
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PersonRemove
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.travelmate.android.ui.components.account.AccountMenuGroup
import com.travelmate.android.ui.components.account.AccountMenuItem
import com.travelmate.android.ui.components.account.AccountPolicy
import com.travelmate.android.ui.components.account.AccountTopBar
import com.travelmate.android.ui.components.account.PolicyDocument
import com.travelmate.android.ui.theme.TmBorder
import com.travelmate.android.ui.theme.TmIceBlue
import com.travelmate.android.ui.theme.TmMuted
import com.travelmate.android.ui.theme.TmNavy
import com.travelmate.android.ui.theme.TmPageBg
import com.travelmate.android.ui.theme.TmTextPrimary
import com.travelmate.android.ui.theme.TravelMateTheme

@Composable
fun PolicyCenterScreen(
    onOpenPolicy: (String) -> Unit,
    onBack: () -> Unit
) {
    val policies = AccountPolicy.policiesCatalog
    Scaffold(
        containerColor = TmPageBg,
        topBar = {
            AccountTopBar(title = "Điều khoản & Chính sách", onBack = onBack)
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            AccountMenuGroup {
                policies.forEachIndexed { index, doc ->
                    AccountMenuItem(
                        icon = policyIcon(doc.id),
                        title = doc.title,
                        onClick = { onOpenPolicy(doc.id) },
                        showDivider = index < policies.lastIndex
                    )
                }
            }

            Text(
                text = "Chính sách riêng của từng Tour hoặc đơn phòng luôn được hiển thị tại màn đặt dịch vụ trước khi bạn xác nhận.",
                color = TmMuted,
                fontSize = 12.5.sp,
                lineHeight = 18.sp,
                modifier = Modifier.padding(horizontal = 20.dp)
            )
        }
    }
}

@Composable
fun PolicyDetailScreen(
    policyId: String,
    onBack: () -> Unit
) {
    val doc = AccountPolicy.findPolicyById(policyId) ?: AccountPolicy.policiesCatalog.first()
    PolicyDetailContent(doc = doc, onBack = onBack)
}

@Composable
fun PolicyDetailContent(
    doc: PolicyDocument,
    onBack: () -> Unit
) {
    Scaffold(
        containerColor = TmPageBg,
        topBar = {
            AccountTopBar(title = doc.title, onBack = onBack)
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = TmIceBlue,
                border = BorderStroke(1.dp, Color(0xFFBFDBFE))
            ) {
                Text(
                    text = doc.statusBadge,
                    color = TmNavy,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }

            Text(
                text = doc.verifiedSummary,
                color = TmTextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                lineHeight = 22.sp
            )

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color.White,
                border = BorderStroke(1.dp, TmBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    doc.sections.forEach { sec ->
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = sec.heading,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = TmNavy
                            )
                            Text(
                                text = sec.body,
                                fontSize = 14.sp,
                                color = TmTextPrimary,
                                lineHeight = 21.sp
                            )
                        }
                    }
                }
            }

            if (doc.pendingOwnerApprovalItems.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFFFFFBEB),
                    border = BorderStroke(1.dp, Color(0xFFFDE68A)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Lưu ý phần chờ chủ dự án phê duyệt",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF92400E)
                        )
                        doc.pendingOwnerApprovalItems.forEach { note ->
                            Text(
                                text = note,
                                fontSize = 13.5.sp,
                                color = Color(0xFF78350F),
                                lineHeight = 20.sp
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
        }
    }
}

private fun policyIcon(policyId: String) = when (policyId) {
    "terms" -> Icons.Default.Description
    "booking_policy" -> Icons.Default.Hotel
    "tour_policy" -> Icons.Default.Map
    "payment_policy" -> Icons.Default.Payments
    "cancellation_refund" -> Icons.AutoMirrored.Filled.Undo
    "voucher_policy" -> Icons.Default.ConfirmationNumber
    "privacy_policy" -> Icons.Default.PrivacyTip
    "security_policy" -> Icons.Default.Shield
    "account_deletion" -> Icons.Default.PersonRemove
    else -> Icons.Default.Description
}

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun PolicyCenterPreview() {
    TravelMateTheme {
        PolicyCenterScreen(onOpenPolicy = {}, onBack = {})
    }
}
