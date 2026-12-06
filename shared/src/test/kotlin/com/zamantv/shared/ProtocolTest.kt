package com.zamantv.shared

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProtocolTest {

    private val snapshot = TvSnapshot(
        powerOn = true,
        channelId = "mbc3",
        channelName = "MBC3",
        volume = 0.4f,
        muted = true,
        playing = false,
        fullscreen = true,
        error = "no_source"
    )

    @Test
    fun `paired message carries token device state and channels`() {
        val channels = listOf(
            ChannelInfo("mbc3", "MBC3", "M3", "Classic Cartoons", "#E85D75", true),
            ChannelInfo("spacetoon", "Spacetoon", "ST", "Classic Cartoons", "#F2A03B", false)
        )
        val json = JSONObject(Messages.paired("tok123", "Zaman TV", snapshot, channels))

        assertEquals("paired", json.getString("type"))
        assertEquals("tok123", json.getString("token"))
        assertEquals(2, json.getJSONArray("channels").length())

        val state = json.getJSONObject("state")
        assertEquals("mbc3", state.getString("channelId"))
        assertEquals("no_source", state.getString("error"))
        assertTrue(state.getBoolean("muted"))

        val parsedChannels = ChannelInfo.listFromJson(json.getJSONArray("channels"))
        assertEquals(channels, parsedChannels)
    }

    @Test
    fun `state snapshot survives a round trip`() {
        val parsed = TvSnapshot.fromJson(snapshot.toJson())
        assertEquals(snapshot, parsed)
    }

    @Test
    fun `command uses documented wire names`() {
        val json = JSONObject(Messages.command(RemoteAction.SET_CHANNEL, "arteenz"))
        assertEquals("command", json.getString("type"))
        assertEquals("setChannel", json.getString("action"))
        assertEquals("arteenz", json.getString("channelId"))
        assertEquals(RemoteAction.SET_CHANNEL, RemoteAction.fromWire("setChannel"))
        assertEquals(RemoteAction.VOLUME_UP, RemoteAction.fromWire("volumeUp"))
        assertEquals(null, RemoteAction.fromWire("explode"))
    }

    @Test
    fun `hello advertises protocol version`() {
        val json = JSONObject(Messages.hello("Zaman TV"))
        assertEquals(ZamanProtocol.VERSION, json.getInt("protocol"))
        assertTrue(json.getBoolean("requiresPair"))
    }

    @Test
    fun `error messages have a code`() {
        val json = JSONObject(Messages.error("bad_pin", "nope"))
        assertEquals("bad_pin", json.getString("code"))
        assertNotNull(json.optString("message"))
    }
}
