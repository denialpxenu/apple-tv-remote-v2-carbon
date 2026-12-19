package com.onyxmoon.appletvremote.v2

import com.onyxmoon.appletvremote.v2.data.InMemoryCredentialStore
import com.onyxmoon.appletvremote.v2.discovery.AppleTvDiscoverySource
import com.onyxmoon.appletvremote.v2.protocol.AppleTvDevice
import com.onyxmoon.appletvremote.v2.protocol.FakeAppleTvServer
import com.onyxmoon.appletvremote.v2.protocol.HidCommand
import com.onyxmoon.appletvremote.v2.protocol.InputAction
import com.onyxmoon.appletvremote.v2.protocol.MediaControlCommand
import com.onyxmoon.appletvremote.v2.protocol.SystemStatus
import com.onyxmoon.appletvremote.v2.siri.SiriAudioStreamer
import com.onyxmoon.appletvremote.v2.ui.RemoteController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private class FakeDiscovery(initial: List<AppleTvDevice>) : AppleTvDiscoverySource {
    private val state = MutableStateFlow(initial)
    override val devices: StateFlow<List<AppleTvDevice>> = state
    override fun start() {}
    override fun stop() {}
    override fun refresh() {}
    override fun addManualDevice(name: String, host: String, port: Int): AppleTvDevice {
        val d = AppleTvDevice("manual:$host:$port", name, host, port, isManual = true)
        state.value = state.value + d
        return d
    }
    override fun removeDevice(id: String) {
        state.value = state.value.filterNot { it.id == id }
    }
}

private class FakeSiri : SiriAudioStreamer {
    var starts = 0
    var stops = 0
    override fun start(onFrames: (List<ByteArray>, Float) -> Unit, onError: (String) -> Unit) {
        starts++
        onFrames(listOf(byteArrayOf(0x48, 0x10, 0x20), byteArrayOf(0x48, 0x30, 0x40)), 0.72f)
    }
    override fun stop() {
        stops++
    }
}

class RemoteControllerV2Test {
    @Test
    fun pairsSwitchesDevicesSupportsKeyboardBackspaceSiriAndAutoReconnectsOnResume() = runBlocking {
        FakeAppleTvServer(expectedPin = "0519", deviceName = "Living Room 4K", deviceId = "atv-living").use { living ->
            FakeAppleTvServer(expectedPin = "8832", deviceName = "Office TV", deviceId = "atv-office").use { office ->
                living.start()
                office.start()

                val dLiving = AppleTvDevice("atv-living", "Living Room 4K", "127.0.0.1", living.port)
                val dOffice = AppleTvDevice("atv-office", "Office TV", "127.0.0.1", office.port)
                val creds = InMemoryCredentialStore()
                val discovery = FakeDiscovery(listOf(dLiving, dOffice))
                val siri = FakeSiri()

                val controller = RemoteController(discovery, creds, siri, ioDispatcher = Dispatchers.IO)
                try {
                    // 1. Select unpaired Living Room -> prompts PIN
                    controller.selectDeviceSync(dLiving)
                    assertEquals("atv-living", controller.uiState.value.pairingDevice?.id)

                    // Wrong PIN rejected cleanly
                    controller.submitPinSync("9999")
                    assertNotNull(controller.uiState.value.pairingError)
                    assertNull(creds.load("atv-living"))

                    // Valid leading-zero PIN pairs, saves creds + lastSelectedDeviceId, and connects
                    controller.submitPinSync("0519")
                    assertNull(controller.uiState.value.pairingDevice)
                    assertTrue(controller.uiState.value.isConnected)
                    assertEquals("atv-living", creds.lastSelectedDeviceId)
                    assertEquals(SystemStatus.Awake, controller.uiState.value.powerState)

                    // 2. Buttons, volume rocker, skip, keyboard insert + backspace, Siri push-to-talk
                    controller.sendButtonSync(HidCommand.Down, InputAction.SingleTap)
                    controller.sendButtonSync(HidCommand.Home, InputAction.Hold)
                    controller.skipBySync(-10.0)
                    assertTrue(controller.handleHardwareVolumeKeySync(volumeUp = false))

                    controller.clearKeyboardTextSync()
                    controller.sendKeyboardTextSync("Silo?")
                    controller.sendKeyboardBackspaceSync()
                    assertEquals("Silo", living.rtiText)

                    controller.startSiriPushToTalkSync()
                    controller.stopSiriPushToTalkSync()
                    assertEquals(1, siri.starts)
                    assertEquals(1, siri.stops)
                    assertTrue(living.siriAudioPackets.isNotEmpty())

                    // 3. Switch dropdown to Office TV -> prompts PIN for Office TV
                    controller.selectDeviceSync(dOffice)
                    assertEquals("atv-office", controller.uiState.value.pairingDevice?.id)
                    controller.submitPinSync("8832")
                    assertTrue(controller.uiState.value.isConnected)
                    assertEquals("atv-office", creds.lastSelectedDeviceId)
                } finally {
                    controller.close()
                }

                // 4. Simulated app cold start / resume: auto-reconnects last paired Apple TV ("atv-office") with ZERO PIN prompt!
                val resumed = RemoteController(discovery, creds, siri, ioDispatcher = Dispatchers.IO)
                try {
                    resumed.onAppResumedSync()
                    assertNull(resumed.uiState.value.pairingDevice)
                    assertTrue(resumed.uiState.value.isConnected)
                    assertEquals("atv-office", resumed.uiState.value.selectedDevice?.id)
                } finally {
                    resumed.close()
                }
            }
        }
    }
}
