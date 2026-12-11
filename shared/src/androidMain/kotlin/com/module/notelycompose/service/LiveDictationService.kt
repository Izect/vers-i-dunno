package com.module.notelycompose.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.os.IBinder
import android.view.KeyEvent
import androidx.compose.ui.text.style.TextAlign
import androidx.core.app.NotificationCompat
import com.module.notelycompose.Arguments.NOTE_ID_PARAM
import com.module.notelycompose.MainActivity
import com.module.notelycompose.bluetooth.BluetoothDictationBridge
import com.module.notelycompose.bluetooth.BluetoothMicManager
import com.module.notelycompose.bluetooth.MediaButtonBroadcastReceiver.Companion.isEarbudOrMediaTriggerKey
import com.module.notelycompose.material.MaterialSpeechParser
import com.module.notelycompose.notes.domain.GetNoteById
import com.module.notelycompose.notes.domain.InsertNoteUseCase
import com.module.notelycompose.notes.domain.UpdateNoteUseCase
import com.module.notelycompose.notes.domain.model.TextAlignDomainModel
import com.module.notelycompose.onboarding.data.PreferencesRepository
import com.module.notelycompose.speech.LiveSpeechRecognizer
import io.github.aakira.napier.Napier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject
import java.util.Locale

class LiveDictationService : Service() {
    private val liveSpeechRecognizer by inject<LiveSpeechRecognizer>()
    private val bluetoothMicManager by inject<BluetoothMicManager>()
    private val bridge by inject<BluetoothDictationBridge>()
    private val insertNoteUseCase by inject<InsertNoteUseCase>()
    private val updateNoteUseCase by inject<UpdateNoteUseCase>()
    private val getNoteByIdUseCase by inject<GetNoteById>()
    private val preferencesRepository by inject<PreferencesRepository>()

    private val serviceScope = CoroutineScope(Dispatchers.Main)
    private var currentNoteId: Long? = null
    private var mediaSession: MediaSession? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        startForeground(NOTIFICATION_ID, buildNotification("Ready", ""))
        isRunning = true
        setupSpeechCallbacks()
    }

    override fun onDestroy() {
        super.onDestroy()
        releaseMediaSession()
        liveSpeechRecognizer.stopListening()
        bridge.setDictationActive(false)
        isRunning = false
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val noteIdExtra = intent.getLongExtra(NOTE_ID_PARAM, -1L)
                val targetNoteId = if (noteIdExtra > 0) noteIdExtra else bridge.activeNoteId
                startDictation(targetNoteId)
            }
            ACTION_STOP -> {
                stopDictation()
            }
        }
        return START_NOT_STICKY
    }

    private fun setupSpeechCallbacks() {
        liveSpeechRecognizer.onPartialResult = { partial ->
            bridge.setPartialText(partial)
            updateNotification("Listening...", partial)
        }

        liveSpeechRecognizer.onFinalResult = { finalSpeech ->
            serviceScope.launch(Dispatchers.IO) {
                appendSpeechToNote(finalSpeech)
            }
        }
    }

    private fun startDictation(noteId: Long?) {
        serviceScope.launch {
            var activeId = noteId
            if (activeId == null || activeId <= 0L) {
                // Automatically create a new note for dictation
                val newId = insertNoteUseCase.execute(
                    title = "BuildARecord",
                    content = "",
                    starred = false,
                    formatting = emptyList(),
                    textAlign = TextAlignDomainModel.Left,
                    recordingPath = ""
                )
                activeId = newId
                if (newId != null) {
                    bridge.emitOpenNote(newId)
                }
            }

            currentNoteId = activeId
            bridge.activeNoteId = activeId
            bridge.setDictationActive(true)

            // Resolve language
            val lang = try {
                preferencesRepository.getDefaultTranscriptionLanguage().firstOrNull() ?: Locale.getDefault().toLanguageTag()
            } catch (e: Exception) {
                Locale.getDefault().toLanguageTag()
            }

            liveSpeechRecognizer.startListening(lang)
            setupMediaSession()
            val deviceName = bluetoothMicManager.connectedDeviceName.value ?: "Microphone"
            updateNotification("Connected to $deviceName", "Listening...")
        }
    }

    private suspend fun appendSpeechToNote(speech: String) {
        val trimmed = speech.trim()
        if (trimmed.isEmpty()) return

        val parsedMaterial = MaterialSpeechParser.parse(trimmed)
        if (parsedMaterial == null) {
            Napier.d("LiveDictationService: Rejected speech - does not match material, length, width, height/thickness: $trimmed")
            updateNotification("Listening...", "Only materials, length, width, height/thickness accepted")
            return
        }

        val formattedEntry = parsedMaterial.toFormattedString()
        bridge.emitAppendedText(formattedEntry)

        val noteId = currentNoteId ?: return
        val existingNote = getNoteByIdUseCase.execute(noteId)
        val updatedContent = if (existingNote != null && existingNote.content.isNotBlank()) {
            "${existingNote.content.trim()}\n\n$formattedEntry"
        } else {
            formattedEntry
        }

        val updatedTitle = if (existingNote == null || existingNote.title.isBlank() || existingNote.title == "Voice Note" || existingNote.title == "BuildARecord") {
            "Record: ${parsedMaterial.materialName}"
        } else {
            existingNote.title
        }

        if (existingNote != null) {
            updateNoteUseCase.execute(
                id = noteId,
                title = updatedTitle,
                content = updatedContent,
                starred = existingNote.starred,
                formatting = existingNote.formatting,
                textAlign = existingNote.textAlign,
                recordingPath = existingNote.recordingPath
            )
        }
        updateNotification("Recorded: ${parsedMaterial.materialName}", formattedEntry.replace("\n", ", "))
    }

    private fun stopDictation() {
        val partial = bridge.livePartialText.value
        if (partial.isNotBlank()) {
            serviceScope.launch(Dispatchers.IO) {
                appendSpeechToNote(partial)
            }
        }

        releaseMediaSession()
        liveSpeechRecognizer.stopListening()
        bridge.setDictationActive(false)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun setupMediaSession() {
        if (mediaSession != null) return
        try {
            mediaSession = MediaSession(this, "BuildARecordLiveDictation").apply {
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
                    .setState(PlaybackState.STATE_PLAYING, PlaybackState.PLAYBACK_POSITION_UNKNOWN, 1.0f)
                    .build()
                setPlaybackState(playbackState)
                setCallback(object : MediaSession.Callback() {
                    override fun onMediaButtonEvent(mediaButtonIntent: Intent): Boolean {
                        val keyEvent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            mediaButtonIntent.getParcelableExtra(Intent.EXTRA_KEY_EVENT, KeyEvent::class.java)
                        } else {
                            @Suppress("DEPRECATION")
                            mediaButtonIntent.getParcelableExtra(Intent.EXTRA_KEY_EVENT)
                        }
                        if (keyEvent?.action == KeyEvent.ACTION_DOWN && isEarbudOrMediaTriggerKey(keyEvent.keyCode)) {
                            Napier.d("LiveDictationService: earbud/media button pressed -> stopping dictation")
                            stopDictation()
                            return true
                        }
                        return super.onMediaButtonEvent(mediaButtonIntent)
                    }

                    override fun onPlay() {
                        stopDictation()
                    }

                    override fun onPause() {
                        stopDictation()
                    }

                    override fun onStop() {
                        stopDictation()
                    }

                    override fun onSkipToNext() {
                        // Earbud double-tap to stop dictation
                        stopDictation()
                    }

                    override fun onSkipToPrevious() {
                        stopDictation()
                    }
                })
                isActive = true
            }
        } catch (e: Exception) {
            Napier.e("LiveDictationService: Failed to setup MediaSession: ${e.message}")
        }
    }

    private fun releaseMediaSession() {
        try {
            mediaSession?.isActive = false
            mediaSession?.release()
            mediaSession = null
        } catch (e: Exception) {
            Napier.e("LiveDictationService: Error releasing MediaSession: ${e.message}")
        }
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Live Voice Dictation",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Status of live speech-to-text dictation into notes"
        }
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(channel)
    }

    private fun buildNotification(status: String, preview: String): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            currentNoteId?.let { putExtra(NOTE_ID_PARAM, it) }
        }
        val openPendingIntent = PendingIntent.getActivity(
            this,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, LiveDictationService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPendingIntent = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val text = if (preview.isNotBlank()) preview else "Speak: Material, Length, Width, Height/Thickness"

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("🎙️ BuildARecord ($status)")
            .setContentText(text)
            .setSmallIcon(android.R.drawable.presence_audio_online)
            .setContentIntent(openPendingIntent)
            .addAction(android.R.drawable.ic_media_pause, "Stop", stopPendingIntent)
            .setOngoing(true)
            .build()
    }

    private fun updateNotification(status: String, preview: String) {
        val manager = getSystemService(NotificationManager::class.java)
        manager.notify(NOTIFICATION_ID, buildNotification(status, preview))
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        var isRunning = false
        const val NOTIFICATION_ID = 2001
        const val CHANNEL_ID = "live_dictation_channel"
        const val ACTION_START = "START_LIVE_DICTATION"
        const val ACTION_STOP = "STOP_LIVE_DICTATION"
    }
}
