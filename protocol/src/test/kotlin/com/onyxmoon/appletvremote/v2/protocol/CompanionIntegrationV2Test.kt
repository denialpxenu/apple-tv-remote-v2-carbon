package com.onyxmoon.appletvremote.v2.protocol

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CompanionIntegrationV2Test {
    @Test
    fun registryDeduplicatesStableRpHaAndPreservesMacForWakeOnLan() {
        val reg = AppleTvRegistry()
        reg.upsertDiscovered(
            serviceName = "Theater Room",
            host = "192.168.1.40",
            port = 49153,
            txtRecords = mapOf("rpHA" to "stable-theater-id", "rpMac" to "AA:BB:CC:DD:EE:FF", "rpMd" to "AppleTV14,1"),
        )
        reg.upsertDiscovered(
            serviceName = "Theater Room",
            host = "192.168.1.99",
            port = 49155,
            txtRecords = mapOf("rpHA" to "stable-theater-id", "rpMac" to "12:34:56:78:9A:BC", "rpMd" to "AppleTV14,1"),
        )
        val list = reg.devices(pairedIds = setOf("stable-theater-id"))
        assertEquals(1, list.size)
        assertEquals("192.168.1.99", list[0].host)
        assertEquals(49155, list[0].port)
        assertTrue(list[0].isPaired)
        assertEquals("12:34:56:78:9A:BC", list[0].macAddress)
    }

    @Test
    fun fullLoopbackCompanionLifecycleCoversPinButtonsTouchMediaKeyboardBackspaceSiriPowerAndApps() = runBlocking {
        FakeAppleTvServer(expectedPin = "0049", deviceName = "Theater ATV").use { server ->
            server.start()

            // Wrong PIN fails
            val bad = CompanionClient("127.0.0.1", server.port)
            bad.startPairing()
            var failed = false
            try {
                bad.finishPairing("9999", "Onyx Remote v2")
            } catch (_: HapAuthenticationException) {
                failed = true
            } finally {
                bad.disconnect()
            }
            assertTrue(failed)

            // Valid PIN with leading zeros pairs cleanly
            val setup = CompanionClient("127.0.0.1", server.port)
            setup.startPairing()
            val creds = setup.finishPairing("0049", "Onyx Remote v2")
            setup.disconnect()

            val client = CompanionClient("127.0.0.1", server.port)
            client.connect(creds)
            try {
                assertTrue(
                    server.receivedIdentifiers.containsAll(
                        listOf("_systemInfo", "_touchStart", "_sessionStart", "TVRCSessionStart", "_tiStart")
                    )
                )

                // All 19 HID buttons + TV double-tap & hold
                for (cmd in HidCommand.entries) {
                    client.pressButton(cmd, InputAction.SingleTap)
                }
                client.pressButton(HidCommand.Home, InputAction.DoubleTap)
                client.pressButton(HidCommand.Home, InputAction.Hold)
                assertTrue(server.hidCommands.map { it.first }.containsAll(HidCommand.entries))

                // Touch surface clamping
                client.sendTouch(-10, 1200, TouchAction.Press)
                client.sendTouch(500, 500, TouchAction.Release)
                client.fetchAttentionState()
                assertEquals(0, server.touchEvents[0].x)
                assertEquals(1000, server.touchEvents[0].y)

                // Media controls: Skip -10/+10, Next/Prev track, Captions
                client.skipBy(-10.0)
                client.skipBy(10.0)
                client.sendMediaControl(MediaControlCommand.NextTrack)
                client.sendMediaControl(MediaControlCommand.PreviousTrack)
                client.toggleCaptions(true)
                assertTrue(server.mediaCommands.any { it.first == MediaControlCommand.NextTrack })
                assertTrue(server.mediaCommands.any { it.first == MediaControlCommand.PreviousTrack })

                // Keyboard RTI: clear, insert, and backspace!
                client.clearText()
                client.inputText("Foundation!")
                client.deleteBackward(1)
                client.fetchAttentionState()
                assertEquals("Foundation", server.rtiText)

                // Siri push-to-talk + _siA Opus packets
                client.startSiri()
                client.sendSiriAudio(listOf(byteArrayOf(0x48, 1, 2), byteArrayOf(0x48, 3, 4)), 0.8f)
                client.stopSiri()
                assertEquals(1, server.siriAudioPackets.size)

                // Power + Launchable apps
                client.pressButton(HidCommand.Sleep, InputAction.SingleTap)
                assertEquals(SystemStatus.Asleep, client.fetchAttentionState())
                client.pressButton(HidCommand.Wake, InputAction.SingleTap)
                assertEquals(SystemStatus.Awake, client.fetchAttentionState())
                assertFalse(client.fetchLaunchableApps().isEmpty())
                client.launchApp("com.apple.TVWatchList")
                assertEquals("com.apple.TVWatchList", server.launchedApps.last())
            } finally {
                client.disconnect()
            }
        }
    }
}
