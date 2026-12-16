package com.travelmate.android.ui.components.account

import com.travelmate.android.data.model.VoucherDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class AccountPolicyTest {

    @Test
    fun userInitials_extractsVietnameseInitialsCleanly() {
        assertEquals("NA", AccountPolicy.userInitials("Nguyễn Văn An"))
        assertEquals("A", AccountPolicy.userInitials("An"))
        assertEquals("U", AccountPolicy.userInitials("   "))
        assertEquals("U", AccountPolicy.userInitials(null))
    }

    @Test
    fun formatDobAndGender_formatsValidAndMissingValues() {
        assertEquals("14/05/1998", AccountPolicy.formatDobDisplay("1998-05-14"))
        assertEquals("Chưa cập nhật", AccountPolicy.formatDobDisplay(null))
        assertEquals("Nam", AccountPolicy.genderDisplayLabel("MALE"))
        assertEquals("Nữ", AccountPolicy.genderDisplayLabel("female"))
        assertEquals("Chưa cập nhật", AccountPolicy.genderDisplayLabel("UNKNOWN"))
    }

    @Test
    fun validateFullNameAndPhone_enforcesConstraints() {
        assertNull(AccountPolicy.validateFullName("Nguyễn Văn An"))
        assertTrue(AccountPolicy.validateFullName("A") != null)
        assertNull(AccountPolicy.validatePhone(""))
        assertNull(AccountPolicy.validatePhone("0912 345 678"))
        assertNull(AccountPolicy.validatePhone("+84912345678"))
        assertTrue(AccountPolicy.validatePhone("12345") != null)
    }

    @Test
    fun validateChangePassword_checksAllRules() {
        val invalid = AccountPolicy.validateChangePassword("", "abc1234", "different")
        assertFalse(invalid.isValid)
        assertTrue(invalid.currentError != null)
        assertTrue(invalid.newError != null)
        assertTrue(invalid.confirmError != null)

        val sameAsOld = AccountPolicy.validateChangePassword("Travel123", "Travel123", "Travel123")
        assertFalse(sameAsOld.isValid)
        assertTrue(sameAsOld.newError != null)

        val valid = AccountPolicy.validateChangePassword("OldPass123", "NewPass456", "NewPass456")
        assertTrue(valid.isValid)
        assertNull(valid.currentError)
        assertNull(valid.newError)
        assertNull(valid.confirmError)
    }

    @Test
    fun vouchers_filtersExpiredAndTargetsAccurately() {
        val today = LocalDate.of(2026, 6, 15)
        val activeCombo = VoucherDto(
            id = 1L,
            code = "COMBO15",
            name = "Combo Tour & Lưu trú",
            description = null,
            discountType = "PERCENT",
            discountValue = 15.0,
            maxDiscountAmount = 500000.0,
            minOrderAmount = 0.0,
            startDate = "2026-01-01",
            endDate = "2026-12-31",
            targetType = "COMBO_ONLY",
            currentlyValid = true
        )
        val expiredVoucher = activeCombo.copy(
            id = 2L,
            code = "OLD2025",
            endDate = "2025-12-31"
        )
        val roomVoucher = activeCombo.copy(
            id = 3L,
            code = "ROOM100",
            discountType = "FIXED",
            discountValue = 100000.0,
            maxDiscountAmount = null,
            minOrderAmount = 500000.0,
            targetType = "ROOM_ONLY"
        )

        assertTrue(AccountPolicy.isVoucherUsableNow(activeCombo, today))
        assertFalse(AccountPolicy.isVoucherUsableNow(expiredVoucher, today))

        val roomOnlyFilters = AccountPolicy.availableWalletFilters(listOf(roomVoucher))
        assertEquals(listOf(VoucherWalletFilter.ALL, VoucherWalletFilter.STAYS), roomOnlyFilters)
        assertTrue(AccountPolicy.matchesWalletFilter(roomVoucher, VoucherWalletFilter.STAYS))
        assertFalse(AccountPolicy.matchesWalletFilter(roomVoucher, VoucherWalletFilter.TOURS))
        assertTrue(AccountPolicy.matchesWalletFilter(activeCombo, VoucherWalletFilter.COMBO))
        assertEquals("100K", AccountPolicy.formatVoucherHeroValue(roomVoucher))
        assertEquals("15%", AccountPolicy.formatVoucherHeroValue(activeCombo))
    }

    @Test
    fun policyCatalog_containsNinePoliciesWithoutExternalBrandLeaks() {
        val expectedIds = setOf(
            "terms",
            "booking_policy",
            "tour_policy",
            "payment_policy",
            "cancellation_refund",
            "voucher_policy",
            "privacy_policy",
            "security_policy",
            "account_deletion"
        )
        assertEquals(expectedIds, AccountPolicy.policiesCatalog.map { it.id }.toSet())
        AccountPolicy.policiesCatalog.forEach { doc ->
            assertTrue(doc.sections.isNotEmpty())
            assertTrue(doc.verifiedSummary.isNotBlank())
            val joined = "${doc.title} ${doc.verifiedSummary} ${doc.sections.joinToString { it.body }}"
            assertFalse(joined.contains("iVIVU", ignoreCase = true))
            assertFalse(joined.contains("1900 1870"))
        }
    }
}
