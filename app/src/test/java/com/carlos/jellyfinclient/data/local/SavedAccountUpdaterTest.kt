package com.carlos.jellyfinclient.data.local

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SavedAccountUpdaterTest {

    @Test
    fun `replaces primary and fallback IP across all matching profiles in place`() {
        val accounts = listOf(
            SavedAccount(
                serverUrl = "http://192.168.1.10:8096",
                accessToken = "tok-1",
                userId = "u1",
                userName = "Carlos",
                fallbackServerUrl = "http://100.64.0.10:8096",
                pinHash = "hash-1",
                pinSalt = "salt-1",
                avatarColorIndex = 2,
            ),
            SavedAccount(
                serverUrl = "http://100.64.0.10:8096",
                accessToken = "tok-2",
                userId = "u2",
                userName = "Ana",
                fallbackServerUrl = "http://192.168.1.10:8096/",
                avatarColorIndex = 4,
            ),
            SavedAccount(
                serverUrl = "https://other.example.com",
                accessToken = "tok-3",
                userId = "u3",
                userName = "Invitado",
            ),
        )

        val updated = SavedAccountUpdater.replaceServerUrl(
            accounts = accounts,
            oldUrl = "http://192.168.1.10:8096",
            newUrl = "http://192.168.1.55:8096/",
        )

        assertEquals(3, updated.size)
        assertEquals("http://192.168.1.55:8096", updated[0].serverUrl)
        assertEquals("http://100.64.0.10:8096", updated[0].fallbackServerUrl)
        assertEquals("hash-1", updated[0].pinHash)
        assertEquals("salt-1", updated[0].pinSalt)
        assertEquals(2, updated[0].avatarColorIndex)

        assertEquals("http://100.64.0.10:8096", updated[1].serverUrl)
        assertEquals("http://192.168.1.55:8096", updated[1].fallbackServerUrl)
        assertEquals(4, updated[1].avatarColorIndex)

        assertEquals("https://other.example.com", updated[2].serverUrl)
    }

    @Test
    fun `deduplicates when profile with new IP already exists`() {
        val accounts = listOf(
            SavedAccount(
                serverUrl = "http://192.168.1.10:8096",
                accessToken = "tok-old",
                userId = "u1",
                userName = "Carlos",
                pinHash = "hash-1",
                pinSalt = "salt-1",
            ),
            SavedAccount(
                serverUrl = "http://192.168.1.55:8096",
                accessToken = "tok-new",
                userId = "u1",
                userName = "Carlos",
            ),
        )

        val updated = SavedAccountUpdater.replaceServerUrl(
            accounts = accounts,
            oldUrl = "http://192.168.1.10:8096",
            newUrl = "http://192.168.1.55:8096",
        )

        assertEquals(1, updated.size)
        assertEquals("http://192.168.1.55:8096", updated[0].serverUrl)
        assertEquals("hash-1", updated[0].pinHash)
        assertEquals("salt-1", updated[0].pinSalt)
    }

    @Test
    fun `matchesSession matches primary or fallback URL`() {
        val account = SavedAccount(
            serverUrl = "http://192.168.1.55:8096",
            accessToken = "tok",
            userId = "u1",
            userName = "Carlos",
            fallbackServerUrl = "http://100.64.0.10:8096",
        )

        assertTrue(SavedAccountUpdater.matchesSession(account, "u1", "http://192.168.1.55:8096/"))
        assertTrue(SavedAccountUpdater.matchesSession(account, "u1", "http://100.64.0.10:8096"))
        assertFalse(SavedAccountUpdater.matchesSession(account, "u2", "http://192.168.1.55:8096"))
        assertFalse(SavedAccountUpdater.matchesSession(account, "u1", "http://192.168.1.99:8096"))
    }
}
