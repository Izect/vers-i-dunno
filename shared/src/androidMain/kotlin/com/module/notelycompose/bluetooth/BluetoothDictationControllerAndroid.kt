package com.module.notelycompose.bluetooth

import android.content.Context
import com.module.notelycompose.extensions.startLiveDictationService
import com.module.notelycompose.extensions.stopLiveDictationService
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow

class BluetoothDictationControllerAndroid(
    private val context: Context,
    private val bridge: BluetoothDictationBridge,
    private val bluetoothMicManager: BluetoothMicManager
) : BluetoothDictationController {

    override val isBluetoothConnected: StateFlow<Boolean> = bridge.isBluetoothConnected
    override val connectedDeviceName: StateFlow<String?> = bridge.connectedDeviceName
    override val isLiveDictationActive: StateFlow<Boolean> = bridge.isLiveDictationActive
    override val livePartialText: StateFlow<String> = bridge.livePartialText
    override val textAppendedEvents: SharedFlow<String> = bridge.textAppendedEvents
    override val openNoteEvents: SharedFlow<Long> = bridge.openNoteEvents
    override val pendingOpenNoteId: StateFlow<Long?> = bridge.pendingOpenNoteId

    override fun startDictation(noteId: Long?) {
        bridge.activeNoteId = noteId
        context.startLiveDictationService(noteId)
    }

    override fun stopDictation() {
        context.stopLiveDictationService()
    }

    override fun setActiveNoteId(noteId: Long?) {
        bridge.activeNoteId = noteId
    }

    override fun consumePendingOpenNote() {
        bridge.consumePendingOpenNote()
    }
}
