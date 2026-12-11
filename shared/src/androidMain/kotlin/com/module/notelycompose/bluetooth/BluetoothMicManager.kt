package com.module.notelycompose.bluetooth

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import io.github.aakira.napier.Napier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed class BluetoothMicEvent {
    data class Connected(val deviceName: String, val audioDeviceInfo: AudioDeviceInfo?) : BluetoothMicEvent()
    object Disconnected : BluetoothMicEvent()
}

class BluetoothMicManager(
    private val context: Context
) {
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val mainHandler = Handler(Looper.getMainLooper())
    private val coroutineScope = CoroutineScope(Dispatchers.Main)

    private val _isBluetoothMicConnected = MutableStateFlow(false)
    val isBluetoothMicConnected: StateFlow<Boolean> = _isBluetoothMicConnected.asStateFlow()

    private val _connectedDeviceName = MutableStateFlow<String?>(null)
    val connectedDeviceName: StateFlow<String?> = _connectedDeviceName.asStateFlow()

    private val _events = MutableSharedFlow<BluetoothMicEvent>(extraBufferCapacity = 10)
    val events: SharedFlow<BluetoothMicEvent> = _events.asSharedFlow()

    private var isListeningForDevices = false

    var onMicConnectedListener: ((deviceName: String) -> Unit)? = null
    var onMicDisconnectedListener: (() -> Unit)? = null

    private val audioDeviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
            addedDevices?.forEach { device ->
                if (device.isSource && isBluetoothAudioDevice(device)) {
                    val name = getDeviceName(device)
                    Napier.d("Bluetooth mic connected via AudioDeviceCallback: $name (type=${device.type})")
                    handleDeviceConnected(name, device)
                }
            }
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
            removedDevices?.forEach { device ->
                if (device.isSource && isBluetoothAudioDevice(device)) {
                    Napier.d("Bluetooth mic removed via AudioDeviceCallback (type=${device.type})")
                    checkConnectionState()
                }
            }
        }
    }

    private val bluetoothReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            when (intent?.action) {
                BluetoothDevice.ACTION_ACL_CONNECTED -> {
                    val device: BluetoothDevice? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
                    } else {
                        @Suppress("DEPRECATION")
                        intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
                    }
                    val name = try {
                        if (hasBluetoothConnectPermission()) device?.name ?: "Bluetooth Device" else "Bluetooth Device"
                    } catch (e: SecurityException) {
                        "Bluetooth Device"
                    }
                    Napier.d("Bluetooth ACL Connected: $name")
                    // Delay briefly to allow audio subsystem to register device
                    mainHandler.postDelayed({ checkConnectionState() }, 1000)
                }

                BluetoothDevice.ACTION_ACL_DISCONNECTED -> {
                    Napier.d("Bluetooth ACL Disconnected")
                    mainHandler.postDelayed({ checkConnectionState() }, 500)
                }

                AudioManager.ACTION_SCO_AUDIO_STATE_UPDATED -> {
                    val state = intent.getIntExtra(AudioManager.EXTRA_SCO_AUDIO_STATE, AudioManager.SCO_AUDIO_STATE_ERROR)
                    Napier.d("SCO Audio State updated: $state")
                }
            }
        }
    }

    fun startListening() {
        if (isListeningForDevices) return
        isListeningForDevices = true

        audioManager.registerAudioDeviceCallback(audioDeviceCallback, mainHandler)

        val filter = IntentFilter().apply {
            addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
            addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
            addAction(AudioManager.ACTION_SCO_AUDIO_STATE_UPDATED)
        }
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.registerReceiver(bluetoothReceiver, filter, Context.RECEIVER_EXPORTED)
            } else {
                context.registerReceiver(bluetoothReceiver, filter)
            }
        } catch (e: Exception) {
            Napier.e("Failed to register bluetoothReceiver: ${e.message}")
        }

        checkConnectionState()
    }

    fun stopListening() {
        if (!isListeningForDevices) return
        isListeningForDevices = false

        try {
            audioManager.unregisterAudioDeviceCallback(audioDeviceCallback)
        } catch (e: Exception) {
            Napier.e("Failed to unregister audioDeviceCallback: ${e.message}")
        }

        try {
            context.unregisterReceiver(bluetoothReceiver)
        } catch (e: Exception) {
            Napier.e("Failed to unregister bluetoothReceiver: ${e.message}")
        }
    }

    fun checkConnectionState() {
        val inputDevices = audioManager.getDevices(AudioManager.GET_DEVICES_INPUTS)
        val btDevice = inputDevices.firstOrNull { it.isSource && isBluetoothAudioDevice(it) }
        if (btDevice != null) {
            val name = getDeviceName(btDevice)
            handleDeviceConnected(name, btDevice)
        } else {
            handleDeviceDisconnected()
        }
    }

    private fun handleDeviceConnected(name: String, device: AudioDeviceInfo?) {
        _isBluetoothMicConnected.value = true
        _connectedDeviceName.value = name
        coroutineScope.launch {
            _events.emit(BluetoothMicEvent.Connected(name, device))
        }
        onMicConnectedListener?.invoke(name)
    }

    private fun handleDeviceDisconnected() {
        if (_isBluetoothMicConnected.value) {
            _isBluetoothMicConnected.value = false
            _connectedDeviceName.value = null
            clearBluetoothAudioRoute()
            coroutineScope.launch {
                _events.emit(BluetoothMicEvent.Disconnected)
            }
            onMicDisconnectedListener?.invoke()
        }
    }

    fun routeAudioToBluetooth(): Boolean {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val commDevices = audioManager.availableCommunicationDevices
                val btDevice = commDevices.firstOrNull {
                    it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                    it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                    it.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                    it.type == AudioDeviceInfo.TYPE_USB_HEADSET
                }
                if (btDevice != null) {
                    audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
                    val result = audioManager.setCommunicationDevice(btDevice)
                    Napier.d("Set communication device to ${btDevice.productName}: $result")
                    return result
                }
            }

            // Fallback for Android 11 and lower or if communication device wasn't set
            audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
            audioManager.startBluetoothSco()
            audioManager.isBluetoothScoOn = true
            Napier.d("Started Bluetooth SCO audio routing")
            return true
        } catch (e: Exception) {
            Napier.e("Error routing audio to Bluetooth: ${e.message}")
            return false
        }
    }

    fun clearBluetoothAudioRoute() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                audioManager.clearCommunicationDevice()
            }
            if (audioManager.isBluetoothScoOn) {
                audioManager.isBluetoothScoOn = false
                audioManager.stopBluetoothSco()
            }
            audioManager.mode = AudioManager.MODE_NORMAL
            Napier.d("Cleared Bluetooth audio route and restored MODE_NORMAL")
        } catch (e: Exception) {
            Napier.e("Error clearing Bluetooth audio route: ${e.message}")
        }
    }

    private fun isBluetoothAudioDevice(device: AudioDeviceInfo): Boolean {
        return device.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
               device.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
               device.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
               device.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
               device.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
               device.type == AudioDeviceInfo.TYPE_USB_HEADSET ||
               device.type == AudioDeviceInfo.TYPE_USB_DEVICE
    }

    @SuppressLint("NewApi")
    private fun getDeviceName(device: AudioDeviceInfo): String {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val name = device.productName.toString()
            if (name.isNotBlank()) name else "Bluetooth Microphone"
        } else {
            "Bluetooth Microphone"
        }
    }

    fun hasBluetoothConnectPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun hasAudioPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }
}
