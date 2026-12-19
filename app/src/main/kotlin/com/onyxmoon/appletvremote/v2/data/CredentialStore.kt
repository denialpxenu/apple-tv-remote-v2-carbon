package com.onyxmoon.appletvremote.v2.data

import com.onyxmoon.appletvremote.v2.protocol.HapCredentials

interface CredentialStore {
    var lastSelectedDeviceId: String?
    fun save(deviceId: String, credentials: HapCredentials)
    fun load(deviceId: String): HapCredentials?
    fun remove(deviceId: String)
    fun pairedDeviceIds(): Set<String>
}

class InMemoryCredentialStore : CredentialStore {
    override var lastSelectedDeviceId: String? = null
    private val map = linkedMapOf<String, HapCredentials>()
    override fun save(deviceId: String, credentials: HapCredentials) { map[deviceId] = credentials }
    override fun load(deviceId: String): HapCredentials? = map[deviceId]
    override fun remove(deviceId: String) {
        map.remove(deviceId)
        if (lastSelectedDeviceId == deviceId) lastSelectedDeviceId = null
    }
    override fun pairedDeviceIds(): Set<String> = map.keys.toSet()
}
