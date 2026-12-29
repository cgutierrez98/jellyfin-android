package com.carlos.jellyfinclient

import com.carlos.jellyfinclient.data.local.PinHasher
import com.carlos.jellyfinclient.data.local.SavedAccount
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PinHasherTest {
    @Test
    fun `hash and verify accepts matching pin and rejects wrong pin`() {
        val (hash, salt) = PinHasher.hashPin("1234")
        assertTrue(PinHasher.verifyPin("1234", hash, salt))
        assertFalse(PinHasher.verifyPin("1235", hash, salt))
        assertFalse(PinHasher.verifyPin("", hash, salt))
    }

    @Test
    fun `hash generates unique random salts`() {
        val (hash1, salt1) = PinHasher.hashPin("4321")
        val (hash2, salt2) = PinHasher.hashPin("4321")
        assertNotEquals(salt1, salt2)
        assertNotEquals(hash1, hash2)
        assertTrue(PinHasher.verifyPin("4321", hash1, salt1))
        assertTrue(PinHasher.verifyPin("4321", hash2, salt2))
    }

    @Test
    fun `saved account hasPin reflects hash and salt presence`() {
        val noPin = SavedAccount(
            serverUrl = "http://192.168.1.37:8096",
            accessToken = "tok",
            userId = "u1",
            userName = "Carlos",
        )
        assertFalse(noPin.hasPin)

        val (hash, salt) = PinHasher.hashPin("2580")
        val withPin = noPin.copy(pinHash = hash, pinSalt = salt)
        assertTrue(withPin.hasPin)
    }
}
