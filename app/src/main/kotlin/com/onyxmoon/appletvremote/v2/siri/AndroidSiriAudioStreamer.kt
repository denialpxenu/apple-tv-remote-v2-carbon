package com.onyxmoon.appletvremote.v2.siri

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaCodec
import android.media.MediaFormat
import android.media.MediaRecorder
import com.onyxmoon.appletvremote.v2.protocol.SiriAudioPacket
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.atomic.AtomicBoolean

class AndroidSiriAudioStreamer : SiriAudioStreamer {
    private val running = AtomicBoolean(false)
    private var workerThread: Thread? = null

    @SuppressLint("MissingPermission")
    override fun start(
        onFrames: (frames: List<ByteArray>, rmsLevel: Float) -> Unit,
        onError: (String) -> Unit,
    ) {
        if (!running.compareAndSet(false, true)) return
        workerThread = Thread({
            var recorder: AudioRecord? = null
            var codec: MediaCodec? = null
            try {
                val sampleRate = 16000
                val frameSamples = 320 // 20 ms mono
                val minBuf = AudioRecord.getMinBufferSize(
                    sampleRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                ).coerceAtLeast(frameSamples * 4)

                recorder = AudioRecord(
                    MediaRecorder.AudioSource.VOICE_RECOGNITION,
                    sampleRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    minBuf,
                )
                check(recorder.state == AudioRecord.STATE_INITIALIZED) { "Microphone initialization failed" }

                val format = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_OPUS, sampleRate, 1).apply {
                    setInteger(MediaFormat.KEY_BIT_RATE, 24000)
                    setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, frameSamples * 2)
                }
                codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_OPUS).apply {
                    configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                    start()
                }

                recorder.startRecording()
                val pcm = ShortArray(frameSamples)
                val info = MediaCodec.BufferInfo()
                val pending = mutableListOf<ByteArray>()
                var ptsUs = 0L

                while (running.get()) {
                    val read = recorder.read(pcm, 0, frameSamples)
                    if (read <= 0) continue
                    val rms = SiriAudioPacket.computeRmsLevel(pcm, read)

                    val inIdx = codec.dequeueInputBuffer(10_000)
                    if (inIdx >= 0) {
                        codec.getInputBuffer(inIdx)?.let { buf ->
                            buf.clear()
                            val bytes = ByteArray(read * 2)
                            ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().put(pcm, 0, read)
                            buf.put(bytes)
                            codec.queueInputBuffer(inIdx, 0, bytes.size, ptsUs, 0)
                            ptsUs += 20_000L
                        }
                    }

                    while (true) {
                        val outIdx = codec.dequeueOutputBuffer(info, 0)
                        if (outIdx < 0) break
                        val outBuf = codec.getOutputBuffer(outIdx)
                        val isConfig = (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0
                        if (outBuf != null && info.size > 0 && !isConfig) {
                            val packet = ByteArray(info.size)
                            outBuf.position(info.offset)
                            outBuf.get(packet)
                            pending.add(packet)
                        }
                        codec.releaseOutputBuffer(outIdx, false)
                    }

                    if (pending.size >= 4) {
                        val batch = pending.toList()
                        pending.clear()
                        onFrames(batch, rms)
                    }
                }
                if (pending.isNotEmpty()) onFrames(pending.toList(), 0f)
            } catch (ex: Throwable) {
                onError(ex.message ?: "Microphone streaming error")
            } finally {
                running.set(false)
                runCatching { recorder?.stop() }
                runCatching { recorder?.release() }
                runCatching { codec?.stop() }
                runCatching { codec?.release() }
            }
        }, "OnyxMoonSiriV2").apply { start() }
    }

    override fun stop() {
        running.set(false)
        runCatching { workerThread?.join(500) }
        workerThread = null
    }
}
