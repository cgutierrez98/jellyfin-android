package com.carlos.jellyfinclient

import com.carlos.jellyfinclient.data.api.ConnectionSecurity
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ConnectionSecurityTest {
    @Test
    fun `allows private LAN and Tailscale hosts over HTTP`() {
        assertTrue(ConnectionSecurity.isPrivateOrTailscaleHost("192.168.1.37"))
        assertTrue(ConnectionSecurity.isPrivateOrTailscaleHost("10.0.0.5"))
        assertTrue(ConnectionSecurity.isPrivateOrTailscaleHost("172.16.0.1"))
        assertTrue(ConnectionSecurity.isPrivateOrTailscaleHost("172.31.255.254"))
        assertTrue(ConnectionSecurity.isPrivateOrTailscaleHost("100.64.0.1"))
        assertTrue(ConnectionSecurity.isPrivateOrTailscaleHost("100.102.153.27"))
        assertTrue(ConnectionSecurity.isPrivateOrTailscaleHost("127.0.0.1"))
        assertTrue(ConnectionSecurity.isPrivateOrTailscaleHost("localhost"))
        assertTrue(ConnectionSecurity.isPrivateOrTailscaleHost("nas.local"))
        assertTrue(ConnectionSecurity.isPrivateOrTailscaleHost("server.tailnet.ts.net"))
        assertTrue(ConnectionSecurity.validateServerUrl("http://192.168.1.37:8096").isSuccess)
        assertTrue(ConnectionSecurity.validateServerUrl("http://100.102.153.27:8096").isSuccess)
    }

    @Test
    fun `blocks public hosts over cleartext HTTP and WS`() {
        assertFalse(ConnectionSecurity.isPrivateOrTailscaleHost("172.32.0.1"))
        assertFalse(ConnectionSecurity.isPrivateOrTailscaleHost("100.128.0.1"))
        assertFalse(ConnectionSecurity.isPrivateOrTailscaleHost("jellyfin.example.com"))
        assertTrue(ConnectionSecurity.validateServerUrl("http://jellyfin.example.com").isFailure)
        assertFalse(ConnectionSecurity.isAllowedUrl("ws://jellyfin.example.com/socket"))
        assertFalse(ConnectionSecurity.isAllowedUrl("http://172.32.0.1:8096"))
    }

    @Test
    fun `allows public hosts over HTTPS and WSS and rejects invalid schemes`() {
        assertTrue(ConnectionSecurity.validateServerUrl("https://jellyfin.example.com").isSuccess)
        assertTrue(ConnectionSecurity.isAllowedUrl("wss://jellyfin.example.com/socket"))
        assertFalse(ConnectionSecurity.isAllowedUrl("ftp://192.168.1.37/file"))
        assertTrue(ConnectionSecurity.validateServerUrl("javascript:alert(1)").isFailure)
    }
}
