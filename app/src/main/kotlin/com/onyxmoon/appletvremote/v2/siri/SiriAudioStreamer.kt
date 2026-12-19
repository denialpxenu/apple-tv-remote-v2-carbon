package com.onyxmoon.appletvremote.v2.siri

interface SiriAudioStreamer {
    fun start(onFrames: (frames: List<ByteArray>, rmsLevel: Float) -> Unit, onError: (String) -> Unit)
    fun stop()
}
