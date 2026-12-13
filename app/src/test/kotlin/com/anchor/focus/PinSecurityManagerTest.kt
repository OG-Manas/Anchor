package com.anchor.focus

import com.anchor.focus.core.security.PinSecurityManager
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PinSecurityManagerTest {

    @Test
    fun `hashPin produces unique salts and verifies matching pin`() {
        val pin = "4829"
        val first = PinSecurityManager.hashPin(pin)
        val second = PinSecurityManager.hashPin(pin)

        assertNotEquals(first.saltBase64, second.saltBase64)
        assertNotEquals(first.hashBase64, second.hashBase64)
        assertTrue(PinSecurityManager.verifyPin(pin, first.hashBase64, first.saltBase64))
        assertTrue(PinSecurityManager.verifyPin(pin, second.hashBase64, second.saltBase64))
    }

    @Test
    fun `verifyPin rejects wrong pin`() {
        val hashed = PinSecurityManager.hashPin("13579")
        assertFalse(PinSecurityManager.verifyPin("13578", hashed.hashBase64, hashed.saltBase64))
        assertFalse(PinSecurityManager.verifyPin("", hashed.hashBase64, hashed.saltBase64))
    }
}
