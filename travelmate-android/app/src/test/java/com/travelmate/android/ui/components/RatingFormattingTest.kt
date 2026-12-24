package com.travelmate.android.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

class RatingFormattingTest {

    @Test
    fun `formatRating5 formats unified 1 to 5 star scores without dividing by two`() {
        assertEquals("0.0", formatRating5(null))
        assertEquals("4.3", formatRating5(4.3))
        assertEquals("4.7", formatRating5(4.65))
        assertEquals("5.0", formatRating5(5))
        assertEquals("1.0", formatRating5(1.0))
        assertEquals("5.0", formatRating5(6.5))
    }
}
