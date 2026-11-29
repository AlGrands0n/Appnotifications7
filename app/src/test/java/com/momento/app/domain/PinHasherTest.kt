package com.momento.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PinHasherTest {

    @Test
    fun correctPinVerifiesAndWrongPinDoesNot() {
        val stored = PinHasher.hash("2468")
        assertTrue(PinHasher.verify("2468", stored))
        assertFalse(PinHasher.verify("2469", stored))
        assertFalse(PinHasher.verify("", stored))
    }

    @Test
    fun samePinGetsADifferentSaltEachTime() {
        assertNotEquals(PinHasher.hash("1234"), PinHasher.hash("1234"))
    }

    @Test
    fun storedValueDoesNotContainThePin() {
        val stored = PinHasher.hash("987654")
        assertFalse(stored.contains("987654"))
        assertTrue(stored.startsWith("pbkdf2_sha256$"))
    }

    @Test
    fun missingOrMalformedStoredValuesNeverMatch() {
        assertFalse(PinHasher.verify("1234", null))
        assertFalse(PinHasher.verify("1234", ""))
        assertFalse(PinHasher.verify("1234", "plain-text-1234"))
        assertFalse(PinHasher.verify("1234", "pbkdf2_sha256\$abc\$AAAA\$AAAA"))
        assertFalse(PinHasher.verify("1234", "other\$120000\$AAAA\$AAAA"))
    }

    @Test
    fun pinLengthAndDigitsAreChecked() {
        assertTrue(PinHasher.isValidPin("1234"))
        assertTrue(PinHasher.isValidPin("12345678"))
        assertFalse(PinHasher.isValidPin("123"))
        assertFalse(PinHasher.isValidPin("123456789"))
        assertFalse(PinHasher.isValidPin("12a4"))
        assertEquals(false, PinHasher.isValidPin(" 1234"))
    }
}
