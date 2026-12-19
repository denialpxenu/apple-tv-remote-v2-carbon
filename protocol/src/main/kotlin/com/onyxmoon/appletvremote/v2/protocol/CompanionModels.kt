package com.onyxmoon.appletvremote.v2.protocol

import java.io.ByteArrayOutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import kotlin.math.sqrt

enum class HidCommand(val code: Int) {
    Up(1),
    Down(2),
    Left(3),
    Right(4),
    Menu(5),
    Select(6),
    Home(7),
    VolumeUp(8),
    VolumeDown(9),
    Siri(10),
    Screensaver(11),
    Sleep(12),
    Wake(13),
    PlayPause(14),
    ChannelIncrement(15),
    ChannelDecrement(16),
    Guide(17),
    PageUp(18),
    PageDown(19);

    companion object {
        fun fromCode(code: Int): HidCommand? = entries.firstOrNull { it.code == code }
    }
}

enum class MediaControlCommand(val code: Int) {
    Play(1),
    Pause(2),
    NextTrack(3),
    PreviousTrack(4),
    GetVolume(5),
    SetVolume(6),
    SkipBy(7),
    FastForwardBegin(8),
    FastForwardEnd(9),
    RewindBegin(10),
    RewindEnd(11),
    GetCaptionSettings(12),
    SetCaptionSettings(13);

    companion object {
        fun fromCode(code: Int): MediaControlCommand? = entries.firstOrNull { it.code == code }
    }
}

enum class InputAction { SingleTap, DoubleTap, Hold }

enum class TouchAction(val code: Int) {
    Press(1),
    Hold(3),
    Release(4),
    Click(5);

    companion object {
        fun fromCode(code: Int): TouchAction? = entries.firstOrNull { it.code == code }
    }
}

enum class SystemStatus(val code: Int) {
    Unknown(0x00),
    Asleep(0x01),
    Screensaver(0x02),
    Awake(0x03),
    Idle(0x04);

    companion object {
        fun fromCode(code: Int): SystemStatus = entries.firstOrNull { it.code == code } ?: Unknown
    }
}

data class AppleTvApp(val bundleId: String, val name: String)

data class AppleTvDevice(
    val id: String,
    val name: String,
    val host: String,
    val port: Int,
    val model: String? = null,
    val macAddress: String? = null,
    val serviceName: String = name,
    val isPaired: Boolean = false,
    val isManual: Boolean = false,
)

object SiriAudioPacket {
    fun buildContent(opusFrames: List<ByteArray>, rmsLevel: Float): Map<Any, Any?> {
        val raw = ByteArrayOutputStream()
        val descriptors = mutableListOf<Map<Any, Any?>>()
        var offset = 0L
        for (frame in opusFrames) {
            if (frame.isEmpty()) continue
            raw.write(frame)
            descriptors.add(linkedMapOf<Any, Any?>(1L to frame.size.toLong(), 2L to offset))
            offset += frame.size.toLong()
        }
        return linkedMapOf(
            3L to raw.toByteArray(),
            4L to rmsLevel.coerceIn(0f, 1f).toDouble(),
            5L to descriptors,
        )
    }

    fun computeRmsLevel(pcm16: ShortArray, sampleCount: Int = pcm16.size): Float {
        val count = minOf(sampleCount, pcm16.size)
        if (count <= 0) return 0f
        var sumSq = 0.0
        for (i in 0 until count) {
            val norm = pcm16[i].toDouble() / Short.MAX_VALUE.toDouble()
            sumSq += norm * norm
        }
        return sqrt(sumSq / count).toFloat().coerceIn(0f, 1f)
    }
}

object WakeOnLan {
    fun buildMagicPacket(macAddress: String): ByteArray {
        val clean = macAddress.trim().split(':', '-').filter { it.isNotBlank() }
        require(clean.size == 6) { "Invalid MAC address: $macAddress" }
        val macBytes = ByteArray(6) { clean[it].toInt(16).toByte() }
        val packet = ByteArray(102)
        for (i in 0 until 6) packet[i] = 0xFF.toByte()
        for (rep in 0 until 16) {
            System.arraycopy(macBytes, 0, packet, 6 + rep * 6, 6)
        }
        return packet
    }

    fun sendBroadcast(macAddress: String, port: Int = 9) {
        val magic = buildMagicPacket(macAddress)
        DatagramSocket().use { sock ->
            sock.broadcast = true
            val pkt = DatagramPacket(magic, magic.size, InetAddress.getByName("255.255.255.255"), port)
            sock.send(pkt)
        }
    }
}

class AppleTvRegistry {
    private val byId = linkedMapOf<String, AppleTvDevice>()
    private val serviceNameToId = mutableMapOf<String, String>()

    @Synchronized
    fun upsertDiscovered(serviceName: String, host: String, port: Int, txtRecords: Map<String, String>) {
        val stableId = txtRecords["rpHA"]?.takeIf { it.isNotBlank() }
            ?: txtRecords["rpBA"]?.takeIf { it.isNotBlank() }
            ?: txtRecords["rpMac"]?.takeIf { it.isNotBlank() }
            ?: serviceName.trim().lowercase()
        val displayName = txtRecords["rpNm"]?.takeIf { it.isNotBlank() } ?: serviceName
        val model = txtRecords["rpMd"]?.takeIf { it.isNotBlank() }
        val mac = txtRecords["rpMac"]?.takeIf { it.isNotBlank() } ?: byId[stableId]?.macAddress
        serviceNameToId[serviceName] = stableId
        byId[stableId] = AppleTvDevice(
            id = stableId,
            name = displayName,
            host = host,
            port = port,
            model = model,
            macAddress = mac,
            serviceName = serviceName,
            isManual = false,
        )
    }

    @Synchronized
    fun upsertManual(name: String, host: String, port: Int = 49153): AppleTvDevice {
        val cleanHost = host.trim()
        val id = "manual:$cleanHost:$port"
        val dev = AppleTvDevice(
            id = id,
            name = name.trim().ifBlank { cleanHost },
            host = cleanHost,
            port = port,
            model = "Manual Apple TV",
            serviceName = id,
            isManual = true,
        )
        byId[id] = dev
        return dev
    }

    @Synchronized
    fun removeByServiceName(serviceName: String) {
        val id = serviceNameToId.remove(serviceName) ?: return
        if (byId[id]?.isManual == false) byId.remove(id)
    }

    @Synchronized
    fun removeById(id: String) {
        val removed = byId.remove(id)
        if (removed != null) serviceNameToId.remove(removed.serviceName)
    }

    @Synchronized
    fun devices(pairedIds: Set<String> = emptySet()): List<AppleTvDevice> =
        byId.values
            .map { it.copy(isPaired = it.id in pairedIds) }
            .sortedWith(compareByDescending<AppleTvDevice> { it.isPaired }.thenBy { it.name.lowercase() })
}
