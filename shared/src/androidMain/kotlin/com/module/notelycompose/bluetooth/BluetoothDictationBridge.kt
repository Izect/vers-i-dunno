package com.module.notelycompose.bluetooth

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

class BluetoothDictationBridge {
    private val _isBluetoothConnected = MutableStateFlow(false)
    val isBluetoothConnected: StateFlow<Boolean> = _isBluetoothConnected.asStateFlow()

    private val _connectedDeviceName = MutableStateFlow<String?>(null)
    val connectedDeviceName: StateFlow<String?> = _connectedDeviceName.asStateFlow()

    private val _isLiveDictationActive = MutableStateFlow(false)
    val isLiveDictationActive: StateFlow<Boolean> = _isLiveDictationActive.asStateFlow()

    private val _livePartialText = MutableStateFlow("")
    val livePartialText: StateFlow<String> = _livePartialText.asStateFlow()

    private val _textAppendedEvents = MutableSharedFlow<String>(extraBufferCapacity = 50)
    val textAppendedEvents: SharedFlow<String> = _textAppendedEvents.asSharedFlow()

    private val _openNoteEvents = MutableSharedFlow<Long>(extraBufferCapacity = 10)
    val openNoteEvents: SharedFlow<Long> = _openNoteEvents.asSharedFlow()

    private val _pendingOpenNoteId = MutableStateFlow<Long?>(null)
    val pendingOpenNoteId: StateFlow<Long?> = _pendingOpenNoteId.asStateFlow()

    var activeNoteId: Long? = null

    fun setBluetoothConnected(connected: Boolean, deviceName: String?) {
        _isBluetoothConnected.value = connected
        _connectedDeviceName.value = if (connected) deviceName else null
    }

    fun setDictationActive(active: Boolean) {
        _isLiveDictationActive.value = active
        if (!active) {
            _livePartialText.value = ""
        }
    }

    fun setPartialText(partial: String) {
        _livePartialText.value = partial
    }

    suspend fun emitAppendedText(text: String) {
        _textAppendedEvents.emit(text)
    }

    suspend fun emitOpenNote(noteId: Long) {
        _pendingOpenNoteId.value = noteId
        _openNoteEvents.emit(noteId)
    }

    fun consumePendingOpenNote() {
        _pendingOpenNoteId.value = null
    }
}
