package com.findmycar.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LicensePlateValidatorTest {

    @Test
    fun `valid modern format returns true and no error`() {
        assertTrue(LicensePlateValidator.isValid("1234BCD"))
        assertNull(LicensePlateValidator.getValidationError("1234BCD"))
    }

    @Test
    fun `valid provincial format returns true and no error`() {
        assertTrue(LicensePlateValidator.isValid("GC1234BC"))
        assertNull(LicensePlateValidator.getValidationError("GC1234BC"))
    }

    @Test
    fun `lowercase and whitespace are normalized`() {
        assertEquals("1234BCD", LicensePlateValidator.normalize(" 1234bcd "))
        assertTrue(LicensePlateValidator.isValid(" 1234bcd "))
        assertTrue(LicensePlateValidator.isValid("gc1234bc"))
    }

    @Test
    fun `vowels are rejected in both formats`() {
        assertFalse(LicensePlateValidator.isValid("1490ATN"))
        assertFalse(LicensePlateValidator.isValid("1490ETN"))
        assertFalse(LicensePlateValidator.isValid("1490ITN"))
        assertFalse(LicensePlateValidator.isValid("1490OTN"))
        assertFalse(LicensePlateValidator.isValid("1490UTN"))
        assertFalse(LicensePlateValidator.isValid("GA1490BD"))
        assertFalse(LicensePlateValidator.isValid("GC1490BA"))
        assertNotNull(LicensePlateValidator.getValidationError("1490ATN"))
    }

    @Test
    fun `letter N tilde is rejected in both formats`() {
        assertFalse(LicensePlateValidator.isValid("1490ÑTN"))
        assertFalse(LicensePlateValidator.isValid("GÑ1490BD"))
        assertFalse(LicensePlateValidator.isValid("GC1490BÑ"))
        assertNotNull(LicensePlateValidator.getValidationError("1490ÑTN"))
    }

    @Test
    fun `wrong lengths and character orders are rejected`() {
        assertFalse(LicensePlateValidator.isValid(""))
        assertFalse(LicensePlateValidator.isValid("149CTN"))
        assertFalse(LicensePlateValidator.isValid("14900CTN"))
        assertFalse(LicensePlateValidator.isValid("1490CT"))
        assertFalse(LicensePlateValidator.isValid("CTN1490"))
        assertFalse(LicensePlateValidator.isValid("G1490BD"))
        assertFalse(LicensePlateValidator.isValid("GC1490BDD"))
        assertFalse(LicensePlateValidator.isValid("Seat Ibiza"))
    }
}
