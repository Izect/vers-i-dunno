package com.module.notelycompose.bluetooth

import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow

interface BluetoothDictationController {
    val isBluetoothConnected: StateFlow<Boolean>
    val connectedDeviceName: StateFlow<String?>
    val isLiveDictationActive: StateFlow<Boolean>
    val livePartialText: StateFlow<String>
    val textAppendedEvents: SharedFlow<String>
    val openNoteEvents: SharedFlow<Long>
    val pendingOpenNoteId: StateFlow<Long?>

    fun startDictation(noteId: Long? = null)
    fun stopDictation()
    fun setActiveNoteId(noteId: Long?)
    fun consumePendingOpenNote()
}
