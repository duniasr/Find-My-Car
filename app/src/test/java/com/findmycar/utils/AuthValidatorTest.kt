package com.findmycar.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthValidatorTest {

    @Test
    fun `detectLoginIdentifierType distinguishes email and username including leading at sign`() {
        assertEquals(LoginIdentifierType.EMPTY, AuthValidator.detectLoginIdentifierType("  "))
        assertEquals(LoginIdentifierType.EMAIL, AuthValidator.detectLoginIdentifierType("laura@gmail.com"))
        assertEquals(LoginIdentifierType.USERNAME, AuthValidator.detectLoginIdentifierType("laura_hn"))
        assertEquals(LoginIdentifierType.USERNAME, AuthValidator.detectLoginIdentifierType("@laura_hn"))
        assertNull(AuthValidator.getLoginIdentifierError("laura@gmail.com"))
        assertNull(AuthValidator.getLoginIdentifierError("@laura_hn"))
        assertNotNull(AuthValidator.getLoginIdentifierError("ab"))
        assertNotNull(AuthValidator.getLoginIdentifierError("laura@"))
    }

    @Test
    fun `valid email passes validation and normalizes lowercase`() {
        assertEquals("laura@gmail.com", AuthValidator.normalizeEmail("  Laura@Gmail.com "))
        assertNull(AuthValidator.getEmailError("laura@gmail.com"))
    }

    @Test
    fun `invalid email returns error`() {
        assertNotNull(AuthValidator.getEmailError(""))
        assertNotNull(AuthValidator.getEmailError("correo-invalido"))
        assertNotNull(AuthValidator.getEmailError("laura@"))
    }

    @Test
    fun `name validation checks minimum length`() {
        assertNotNull(AuthValidator.getNameError(""))
        assertNotNull(AuthValidator.getNameError("A"))
        assertNull(AuthValidator.getNameError("Laura"))
    }

    @Test
    fun `username normalizes and validates allowed characters`() {
        assertEquals("laura_hn.07", AuthValidator.normalizeUsername(" @Laura_HN.07 "))
        assertNull(AuthValidator.getUsernameError("@laura_hn"))
        assertNotNull(AuthValidator.getUsernameError("ab"))
        assertNotNull(AuthValidator.getUsernameError("usuario con espacios"))
    }

    @Test
    fun `strong password requires 8 chars, letter and digit`() {
        val weak = AuthValidator.evaluatePassword("abcdefg")
        assertFalse(weak.hasMinLength)
        assertTrue(weak.hasLetter)
        assertFalse(weak.hasDigit)
        assertFalse(weak.isStrong)

        assertNotNull(AuthValidator.getStrongPasswordError(""))
        assertNotNull(AuthValidator.getStrongPasswordError("abc123"))
        assertNotNull(AuthValidator.getStrongPasswordError("abcdefgh"))
        assertNotNull(AuthValidator.getStrongPasswordError("12345678"))
        assertNull(AuthValidator.getStrongPasswordError("Clave1234"))
    }

    @Test
    fun `login password and confirmation validation work properly`() {
        assertNotNull(AuthValidator.getLoginPasswordError("12345"))
        assertNull(AuthValidator.getLoginPasswordError("123456"))
        assertNotNull(AuthValidator.getConfirmPasswordError("Clave1234", "Otra1234"))
        assertNull(AuthValidator.getConfirmPasswordError("Clave1234", "Clave1234"))
    }
}
