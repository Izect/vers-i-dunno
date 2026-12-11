package com.module.notelycompose.bluetooth

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

class BluetoothDictationControllerIOS : BluetoothDictationController {
    override val isBluetoothConnected: StateFlow<Boolean> = MutableStateFlow(false).asStateFlow()
    override val connectedDeviceName: StateFlow<String?> = MutableStateFlow<String?>(null).asStateFlow()
    override val isLiveDictationActive: StateFlow<Boolean> = MutableStateFlow(false).asStateFlow()
    override val livePartialText: StateFlow<String> = MutableStateFlow("").asStateFlow()
    override val textAppendedEvents: SharedFlow<String> = MutableSharedFlow<String>().asSharedFlow()
    override val openNoteEvents: SharedFlow<Long> = MutableSharedFlow<Long>().asSharedFlow()
    override val pendingOpenNoteId: StateFlow<Long?> = MutableStateFlow<Long?>(null).asStateFlow()

    override fun startDictation(noteId: Long?) {}
    override fun stopDictation() {}
    override fun setActiveNoteId(noteId: Long?) {}
    override fun consumePendingOpenNote() {}
}
