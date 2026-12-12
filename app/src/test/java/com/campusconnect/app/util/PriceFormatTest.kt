package com.campusconnect.app.util

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PriceFormatTest {

    private val en = Locale.US
    private val from = "From %s"
    private val upTo = "Up to %s"

    @Test fun format_usesTakaSignAndGrouping() {
        assertEquals("৳0", PriceFormat.format(0, en))
        assertEquals("৳650", PriceFormat.format(650, en))
        assertEquals("৳1,200", PriceFormat.format(1_200, en))
        assertEquals("৳1,000,000", PriceFormat.format(1_000_000, en))
    }

    @Test fun format_followsTheLocaleGrouping() =
        assertEquals("৳1.200", PriceFormat.format(1_200, Locale.GERMANY))

    @Test fun range_bothBounds() =
        assertEquals("৳500 – ৳2,000", PriceFormat.range(500, 2_000, from, upTo, en))

    @Test fun range_oneBound() {
        assertEquals("From ৳500", PriceFormat.range(500, null, from, upTo, en))
        assertEquals("Up to ৳3,000", PriceFormat.range(null, 3_000, from, upTo, en))
    }

    @Test fun range_noBounds_isNull() = assertNull(PriceFormat.range(null, null, from, upTo, en))
}
