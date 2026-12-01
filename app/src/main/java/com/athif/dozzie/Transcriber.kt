package com.athif.dozzie

import kotlinx.coroutines.flow.StateFlow

/**
 * Speech-to-text abstraction for the chat's voice input.
 *
 * A Whisper-backed implementation will implement this interface when the
 * backend is ready, without any of the chat UI knowing the difference.
 */
interface Transcriber {
    val partial: StateFlow<String>
    val isListening: StateFlow<Boolean>
    val amplitude: StateFlow<Float>
    val isAvailable: Boolean
    fun start()
    fun stop()
    fun destroy()
}
