package com.module.notelycompose

import android.os.Bundle
import android.os.SystemClock
import android.view.KeyEvent
import android.media.session.MediaSession
import android.media.session.PlaybackState
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import audio.utils.LauncherHolder
import org.koin.android.ext.android.inject
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import com.google.accompanist.systemuicontroller.rememberSystemUiController
import com.module.notelycompose.onboarding.data.PreferencesRepository
import com.module.notelycompose.platform.Theme
import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.module.notelycompose.bluetooth.BluetoothDictationBridge
import com.module.notelycompose.bluetooth.BluetoothMicEvent
import com.module.notelycompose.bluetooth.BluetoothMicManager
import com.module.notelycompose.bluetooth.MediaButtonBroadcastReceiver.Companion.isEarbudOrMediaTriggerKey
import com.module.notelycompose.extensions.startLiveDictationService
import com.module.notelycompose.extensions.stopLiveDictationService
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {
    private val fileSaverLauncherHolder by inject<FileSaverLauncherHolder>()
    private val folderPickerLauncherHolder by inject<FolderPickerLauncherHolder>()
    private val bluetoothMicManager by inject<BluetoothMicManager>()
    private val dictationBridge by inject<BluetoothDictationBridge>()
    private var mediaSession: MediaSession? = null
    private var lastToggleTime = 0L
    private var pendingStartRecordingFromDeepLink = false

    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { results ->
            if (results[Manifest.permission.RECORD_AUDIO] == true) {
                bluetoothMicManager.checkConnectionState()
                if (pendingStartRecordingFromDeepLink) {
                    pendingStartRecordingFromDeepLink = false
                    startNewRecordingFromTrigger()
                }
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        injectLauncher()
        setupFileSaverLauncher()
        setupFolderPickerLauncher()
        checkAndRequestPermissions()
        observeBluetoothEvents()
        setupMediaSession()
        handleIncomingIntent(intent)
        enableEdgeToEdge()
        setContent {
            val systemUiController = rememberSystemUiController()
            val preferenceRepository by inject<PreferencesRepository>()
            val uiMode by preferenceRepository.getTheme().collectAsState(Theme.SYSTEM.name)
            val darkTheme = when (uiMode) {
                Theme.DARK.name -> true
                Theme.LIGHT.name -> false
                else -> isSystemInDarkTheme()
            }
            systemUiController.setSystemBarsColor(
                color = Color.Transparent,
                darkIcons = !darkTheme
            )
            App()
        }
    }

    override fun onStart() {
        super.onStart()
        bluetoothMicManager.startListening()
        mediaSession?.isActive = true
    }

    override fun onResume() {
        super.onResume()
        mediaSession?.isActive = true
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    override fun onDestroy() {
        super.onDestroy()
        bluetoothMicManager.stopListening()
        try {
            mediaSession?.isActive = false
            mediaSession?.release()
            mediaSession = null
        } catch (e: Exception) {
            // ignore
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN && isTriggerKey(event)) {
            toggleDictationFromMicButton()
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (event != null && isTriggerKey(event)) {
            toggleDictationFromMicButton()
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    private fun isTriggerKey(event: KeyEvent): Boolean {
        return isEarbudOrMediaTriggerKey(event.keyCode) ||
                ((event.keyCode == KeyEvent.KEYCODE_VOLUME_UP || event.keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) && event.device?.isExternal == true)
    }

    private fun setupMediaSession() {
        try {
            mediaSession = MediaSession(this, "BuildARecordActivityMediaSession").apply {
                setFlags(MediaSession.FLAG_HANDLES_MEDIA_BUTTONS or MediaSession.FLAG_HANDLES_TRANSPORT_CONTROLS)
                val playbackState = PlaybackState.Builder()
                    .setActions(
                        PlaybackState.ACTION_PLAY or
                        PlaybackState.ACTION_PAUSE or
                        PlaybackState.ACTION_PLAY_PAUSE or
                        PlaybackState.ACTION_STOP or
                        PlaybackState.ACTION_SKIP_TO_NEXT or
                        PlaybackState.ACTION_SKIP_TO_PREVIOUS
                    )
                    .setState(PlaybackState.STATE_PAUSED, PlaybackState.PLAYBACK_POSITION_UNKNOWN, 1.0f)
                    .build()
                setPlaybackState(playbackState)
                setCallback(object : MediaSession.Callback() {
                    override fun onMediaButtonEvent(mediaButtonIntent: android.content.Intent): Boolean {
                        val keyEvent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            mediaButtonIntent.getParcelableExtra(android.content.Intent.EXTRA_KEY_EVENT, KeyEvent::class.java)
                        } else {
                            @Suppress("DEPRECATION")
                            mediaButtonIntent.getParcelableExtra(android.content.Intent.EXTRA_KEY_EVENT)
                        }
                        if (keyEvent?.action == KeyEvent.ACTION_DOWN && isTriggerKey(keyEvent)) {
                            toggleDictationFromMicButton()
                            return true
                        }
                        return super.onMediaButtonEvent(mediaButtonIntent)
                    }

                    override fun onPlay() {
                        toggleDictationFromMicButton()
                    }

                    override fun onPause() {
                        toggleDictationFromMicButton()
                    }

                    override fun onStop() {
                        toggleDictationFromMicButton()
                    }

                    override fun onSkipToNext() {
                        // Earbud double-tap frequently maps to skip-to-next
                        toggleDictationFromMicButton()
                    }

                    override fun onSkipToPrevious() {
                        toggleDictationFromMicButton()
                    }
                })
                isActive = true
            }
        } catch (e: Exception) {
            io.github.aakira.napier.Napier.e("MainActivity: setupMediaSession error: ${e.message}")
        }
    }

    private fun toggleDictationFromMicButton() {
        val now = SystemClock.elapsedRealtime()
        if (now - lastToggleTime < 400) return
        lastToggleTime = now

        if (dictationBridge.isLiveDictationActive.value) {
            stopLiveDictationService()
        } else {
            startLiveDictationService(dictationBridge.activeNoteId)
        }
    }

    private fun checkAndRequestPermissions() {
        val permissions = mutableListOf<String>()
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            permissions.add(Manifest.permission.RECORD_AUDIO)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
                permissions.add(Manifest.permission.BLUETOOTH_CONNECT)
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                permissions.add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        if (permissions.isNotEmpty()) {
            permissionLauncher.launch(permissions.toTypedArray())
        }
    }

    private fun observeBluetoothEvents() {
        lifecycleScope.launch {
            bluetoothMicManager.events.collect { event ->
                when (event) {
                    is BluetoothMicEvent.Connected -> {
                        dictationBridge.setBluetoothConnected(true, event.deviceName)
                        startLiveDictationService(dictationBridge.activeNoteId)
                    }
                    is BluetoothMicEvent.Disconnected -> {
                        dictationBridge.setBluetoothConnected(false, null)
                        stopLiveDictationService()
                    }
                }
            }
        }
    }

    private fun setupFileSaverLauncher() {
        fileSaverLauncherHolder.fileSaverLauncher =
            registerForActivityResult(ActivityResultContracts.CreateDocument("audio/wav")) { uri: Uri? ->
                uri?.let {
                    fileSaverLauncherHolder.onFileSaved?.invoke(uri.toString())
                }
            }
    }

    private fun setupFolderPickerLauncher() {
        folderPickerLauncherHolder.folderPickerLauncher =
            registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri: Uri? ->
                if (uri != null) {
                    contentResolver.takePersistableUriPermission(
                        uri,
                        android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or
                                android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                    )
                }
                // Always invoke callback, even if uri is null
                folderPickerLauncherHolder.onFolderSelected?.invoke(uri)
            }
    }

    private fun injectLauncher() {
        val launcherHolder by inject<LauncherHolder>()
        launcherHolder.init(this)
    }

    private fun handleIncomingIntent(incomingIntent: Intent?) {
        if (incomingIntent == null) return

        val dataUri = incomingIntent.data
        val isDeepLinkRecord = dataUri?.scheme.equals("buildarecord", ignoreCase = true) &&
                dataUri?.host.equals("record", ignoreCase = true)
        val featureExtra = incomingIntent.getStringExtra("feature")?.trim()?.lowercase()
        val isFeatureRecord = featureExtra != null &&
                (featureExtra.contains("record") || featureExtra.contains("note"))
        val isExtraStart = incomingIntent.getBooleanExtra(EXTRA_START_RECORDING, false)

        if (!isDeepLinkRecord && !isFeatureRecord && !isExtraStart) return

        // Consume intent trigger so rotation does not re-trigger it
        incomingIntent.data = null
        incomingIntent.removeExtra("feature")
        incomingIntent.removeExtra(EXTRA_START_RECORDING)

        val hasAudioPermission = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        if (hasAudioPermission) {
            startNewRecordingFromTrigger()
        } else {
            pendingStartRecordingFromDeepLink = true
        }
    }

    private fun startNewRecordingFromTrigger() {
        if (!dictationBridge.isLiveDictationActive.value) {
            dictationBridge.activeNoteId = null
            startLiveDictationService(null)
        }
    }

    companion object {
        const val EXTRA_START_RECORDING = "extra_start_recording"
    }
}
