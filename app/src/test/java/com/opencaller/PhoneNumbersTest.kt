package com.opencaller

import com.opencaller.util.PhoneNumbers
import org.junit.Assert.assertEquals
import org.junit.Test

class PhoneNumbersTest {
    private val canonical = "+919876543210"

    @Test fun plusNinetyOneWithSpaces() = assertEquals(canonical, PhoneNumbers.normalize("+91 98765 43210"))
    @Test fun plusNinetyOneWithDashesAndBrackets() = assertEquals(canonical, PhoneNumbers.normalize("+91-(98765)-43210"))
    @Test fun leadingZeroTrunkPrefix() = assertEquals(canonical, PhoneNumbers.normalize("098765 43210"))
    @Test fun doubleZeroInternational() = assertEquals(canonical, PhoneNumbers.normalize("0091 98765 43210"))
    @Test fun ninetyOneWithoutPlus() = assertEquals(canonical, PhoneNumbers.normalize("91 98765 43210"))
    @Test fun bareTenDigits() = assertEquals(canonical, PhoneNumbers.normalize("9876543210"))
    @Test fun surroundingWhitespace() = assertEquals(canonical, PhoneNumbers.normalize("  9876543210 \n"))
    @Test fun foreignNumberKeepsCountryCode() = assertEquals("+15555550100", PhoneNumbers.normalize("+1 (555) 555-0100"))
    @Test fun shortCodeKeptAsDigits() = assertEquals("1909", PhoneNumbers.normalize("1909"))
    @Test fun emptyAndNull() {
        assertEquals("", PhoneNumbers.normalize(null))
        assertEquals("", PhoneNumbers.normalize("   "))
        assertEquals("", PhoneNumbers.normalize("Private"))
    }
    @Test fun fictionalExampleRangeIsStable() =
        assertEquals("+910000000101", PhoneNumbers.normalize("+91 00000 00101"))
    @Test fun lastTen() {
        assertEquals("9876543210", PhoneNumbers.lastTen("+91 98765 43210"))
        assertEquals("9876543210", PhoneNumbers.lastTen("09876543210"))
    }
    @Test fun pretty() {
        assertEquals("+91 98765 43210", PhoneNumbers.pretty(canonical))
        assertEquals("+15555550100", PhoneNumbers.pretty("+15555550100"))
    }
}
