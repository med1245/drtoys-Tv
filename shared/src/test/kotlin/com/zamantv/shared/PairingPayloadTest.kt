package com.zamantv.shared

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PairingPayloadTest {

    @Test
    fun `round trips a QR payload`() {
        val original = PairingPayload(
            host = "192.168.1.24",
            port = 8765,
            pin = "482913",
            deviceName = "Zaman TV · Living Room"
        )
        val parsed = PairingPayload.parse(original.toUri())
        assertEquals(original, parsed)
    }

    @Test
    fun `accepts an http payload with pin`() {
        val parsed = PairingPayload.parse("http://192.168.0.10:9000/pair?pin=123456")
        assertEquals("192.168.0.10", parsed?.host)
        assertEquals(9000, parsed?.port)
        assertEquals("123456", parsed?.pin)
    }

    @Test
    fun `rejects foreign schemes and missing pins`() {
        assertNull(PairingPayload.parse("https://example.com/zamantv/"))
        assertNull(PairingPayload.parse("zamanremote://pair?host=10.0.0.2"))
        assertNull(PairingPayload.parse("zamanremote://pair?host=10.0.0.2&pin=abcd"))
        assertNull(PairingPayload.parse("not a uri at all"))
        assertNull(PairingPayload.parse(null))
    }

    @Test
    fun `defaults the port when it is absent`() {
        val parsed = PairingPayload.parse("zamanremote://pair?host=10.0.0.2&pin=1234")
        assertEquals(ZamanProtocol.DEFAULT_PORT, parsed?.port)
    }
}
