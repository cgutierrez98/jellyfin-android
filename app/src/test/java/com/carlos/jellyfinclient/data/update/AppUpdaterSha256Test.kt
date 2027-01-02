package com.carlos.jellyfinclient.data.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AppUpdaterSha256Test {

    private val sampleHash = "a1b2c3d4e5f60718293a4b5c6d7e8f901234567890abcdef1234567890abcdef"

    @Test
    fun `extracts hash from GitHub asset digest`() {
        val result = AppUpdater.extractExpectedSha256(
            assetDigest = "sha256:${sampleHash.uppercase()}",
            releaseBody = "",
            assetName = "app-release.apk",
        )
        assertEquals(sampleHash, result)
    }

    @Test
    fun `falls back to release notes body`() {
        val body = """
            ## Cambios
            - Correcciones varias
            SHA-256: $sampleHash
        """.trimIndent()
        val result = AppUpdater.extractExpectedSha256(
            assetDigest = null,
            releaseBody = body,
            assetName = "app-release.apk",
        )
        assertEquals(sampleHash, result)
    }

    @Test
    fun `returns null when no valid sha256 exists`() {
        val result = AppUpdater.extractExpectedSha256(
            assetDigest = "sha256:invalid",
            releaseBody = "Release notes without checksum",
            assetName = "app-release.apk",
        )
        assertNull(result)
    }
}
