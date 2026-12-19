package com.onyxmoon.appletvremote.v2.discovery

import com.onyxmoon.appletvremote.v2.protocol.AppleTvDevice
import kotlinx.coroutines.flow.StateFlow

interface AppleTvDiscoverySource {
    val devices: StateFlow<List<AppleTvDevice>>
    fun start()
    fun stop()
    fun refresh()
    fun addManualDevice(name: String, host: String, port: Int = 49153): AppleTvDevice
    fun removeDevice(id: String)
}
