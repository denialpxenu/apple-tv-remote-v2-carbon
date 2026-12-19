package com.onyxmoon.appletvremote.v2.protocol

import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.Closeable
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors

data class RecordedTouch(val x: Int, val y: Int, val action: TouchAction)
data class RecordedSiriAudio(val rawOpus: ByteArray, val rmsLevel: Double, val frameSizes: List<Int>)

class FakeAppleTvServer(
    val expectedPin: String = "1234",
    val deviceName: String = "Simulator ATV",
    val deviceId: String = "sim-atv-v2",
    private val bindPort: Int = 0,
) : Closeable {
    private val auth = HapServerAuth(expectedPin, deviceId.encodeToByteArray())
    private val executor = Executors.newCachedThreadPool()
    private var serverSocket: ServerSocket? = null
    @Volatile
    private var running = false

    val port: Int
        get() = serverSocket?.localPort ?: error("Server not started")

    val receivedIdentifiers = CopyOnWriteArrayList<String>()
    val hidCommands = CopyOnWriteArrayList<Pair<HidCommand, Boolean>>()
    val touchEvents = CopyOnWriteArrayList<RecordedTouch>()
    val mediaCommands = CopyOnWriteArrayList<Pair<MediaControlCommand, Map<Any, Any?>>>()
    val siriAudioPackets = CopyOnWriteArrayList<RecordedSiriAudio>()
    val launchedApps = CopyOnWriteArrayList<String>()

    @Volatile
    var rtiText: String = "Initial Search"
    private val rtiSessionUuid = "fedcba9876543210".encodeToByteArray()

    @Volatile
    var powerState: SystemStatus = SystemStatus.Awake

    var installedApps: Map<String, String> = linkedMapOf(
        "com.apple.TVWatchList" to "Apple TV",
        "com.netflix.Netflix" to "Netflix",
        "com.google.ios.youtube" to "YouTube",
        "com.disney.disneyplus" to "Disney+",
        "com.plexapp.plex" to "Plex",
    )

    fun start() {
        val ss = ServerSocket(bindPort, 8, InetAddress.getByName("127.0.0.1"))
        serverSocket = ss
        running = true
        executor.submit {
            while (running) {
                val client = try { ss.accept() } catch (_: Exception) { break }
                executor.submit { handleClient(client) }
            }
        }
    }

    private fun handleClient(socket: Socket) {
        val codec = CompanionFrameCodec()
        var psStep = 0
        socket.use { s ->
            val input = BufferedInputStream(s.getInputStream())
            val output = BufferedOutputStream(s.getOutputStream())
            while (running) {
                val frame = try { codec.readFrame(input) } catch (_: Exception) { break }
                val msg = runCatching { OpackCodec.unpackFrameMap(frame.payload) }.getOrNull() ?: continue
                when (frame.type) {
                    CompanionFrameType.PS_Start -> {
                        psStep = 1
                        val m2 = auth.handlePairSetupM1(msg["_pd"] as ByteArray)
                        codec.writeFrame(output, CompanionFrameType.PS_Next, OpackCodec.pack(mapOf("_pd" to m2)))
                    }
                    CompanionFrameType.PS_Next -> {
                        val pd = msg["_pd"] as ByteArray
                        val seq = Tlv8Codec.read(pd)[TlvTag.SeqNo]?.firstOrNull()?.toInt() ?: 0
                        val reply = if (seq == 3 || psStep == 1) {
                            psStep = 3
                            auth.handlePairSetupM3(pd)
                        } else {
                            psStep = 5
                            auth.handlePairSetupM5(pd)
                        }
                        codec.writeFrame(output, CompanionFrameType.PS_Next, OpackCodec.pack(mapOf("_pd" to reply)))
                    }
                    CompanionFrameType.PV_Start -> {
                        val m2 = auth.handlePairVerifyM1(msg["_pd"] as ByteArray)
                        codec.writeFrame(output, CompanionFrameType.PV_Next, OpackCodec.pack(mapOf("_pd" to m2)))
                    }
                    CompanionFrameType.PV_Next -> {
                        val m4 = auth.handlePairVerifyM3(msg["_pd"] as ByteArray)
                        codec.writeFrame(output, CompanionFrameType.PV_Next, OpackCodec.pack(mapOf("_pd" to m4)))
                        if (Tlv8Codec.errorCode(Tlv8Codec.read(m4)) == null) {
                            val keys = auth.deriveTransportKeys()
                            codec.enableEncryption(keys.serverToClientKey, keys.clientToServerKey)
                        }
                    }
                    CompanionFrameType.E_OPACK,
                    CompanionFrameType.U_OPACK,
                    -> handleOpack(msg, output, codec)
                    else -> Unit
                }
            }
        }
    }

    private fun handleOpack(msg: Map<Any, Any?>, output: BufferedOutputStream, codec: CompanionFrameCodec) {
        val id = msg["_i"] as? String ?: return
        val xid = (msg["_x"] as? Number)?.toLong() ?: 0L
        val msgType = (msg["_t"] as? Number)?.toInt() ?: 0
        @Suppress("UNCHECKED_CAST")
        val content = msg["_c"] as? Map<Any, Any?> ?: emptyMap()
        receivedIdentifiers.add(id)

        val responseContent: Map<Any, Any?> = when (id) {
            "_sessionStart" -> linkedMapOf("_sid" to 0x654321L)
            "_hidC" -> {
                val cmd = HidCommand.fromCode((content["_hidC"] as? Number)?.toInt() ?: -1)
                val down = (content["_hBtS"] as? Number)?.toInt() == 1
                if (cmd != null) {
                    hidCommands.add(cmd to down)
                    if (!down && cmd == HidCommand.Sleep) powerState = SystemStatus.Asleep
                    if (!down && cmd == HidCommand.Wake) powerState = SystemStatus.Awake
                }
                emptyMap()
            }
            "_hidT" -> {
                val x = (content["_cx"] as? Number)?.toInt() ?: 0
                val y = (content["_cy"] as? Number)?.toInt() ?: 0
                val act = TouchAction.fromCode((content["_tPh"] as? Number)?.toInt() ?: -1) ?: TouchAction.Press
                touchEvents.add(RecordedTouch(x, y, act))
                emptyMap()
            }
            "_mcc" -> {
                MediaControlCommand.fromCode((content["_mcc"] as? Number)?.toInt() ?: -1)?.let {
                    mediaCommands.add(it to content)
                }
                emptyMap()
            }
            "_tiStart" -> linkedMapOf("_tiD" to BinaryPlistRti.buildSessionStatePayload(rtiSessionUuid, rtiText))
            "_tiC" -> {
                (content["_tiD"] as? ByteArray)?.let { raw ->
                    val op = BinaryPlistRti.parseTextOperations(raw)
                    if (op.textToAssert != null) rtiText = op.textToAssert
                    if (op.deletionCount > 0) rtiText = rtiText.dropLast(op.deletionCount)
                    if (op.insertionText != null) rtiText += op.insertionText
                }
                emptyMap()
            }
            "_siA" -> {
                val raw = content[3L] as? ByteArray ?: ByteArray(0)
                val rms = (content[4L] as? Number)?.toDouble() ?: 0.0
                @Suppress("UNCHECKED_CAST")
                val frames = (content[5L] as? List<Map<Any, Any?>>).orEmpty()
                siriAudioPackets.add(RecordedSiriAudio(raw, rms, frames.mapNotNull { (it[1L] as? Number)?.toInt() }))
                emptyMap()
            }
            "FetchAttentionState" -> linkedMapOf("state" to powerState.code.toLong())
            "FetchLaunchableApplicationsEvent" -> installedApps.toMap()
            "_launchApp" -> {
                (content["_bundleID"] as? String)?.let { launchedApps.add(it) }
                emptyMap()
            }
            else -> emptyMap()
        }

        if (msgType == 2) {
            codec.writeFrame(
                output,
                CompanionFrameType.E_OPACK,
                OpackCodec.pack(linkedMapOf("_t" to 3L, "_x" to xid, "_c" to responseContent)),
            )
        }
    }

    override fun close() {
        running = false
        runCatching { serverSocket?.close() }
        executor.shutdownNow()
    }
}
