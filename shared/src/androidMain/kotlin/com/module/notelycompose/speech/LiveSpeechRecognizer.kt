package com.module.notelycompose.speech

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import com.module.notelycompose.bluetooth.BluetoothMicManager
import io.github.aakira.napier.Napier
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

class LiveSpeechRecognizer(
    private val context: Context,
    private val bluetoothMicManager: BluetoothMicManager
) {
    private var speechRecognizer: SpeechRecognizer? = null
    private val mainHandler = Handler(Looper.getMainLooper())

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _partialText = MutableStateFlow("")
    val partialText: StateFlow<String> = _partialText.asStateFlow()

    private var activeLanguage: String = Locale.getDefault().toLanguageTag()

    var onPartialResult: ((String) -> Unit)? = null
    var onFinalResult: ((String) -> Unit)? = null
    var onErrorCallback: ((Int) -> Unit)? = null

    private val recognitionListener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {
            Napier.d("SpeechRecognizer: onReadyForSpeech")
        }

        override fun onBeginningOfSpeech() {
            Napier.d("SpeechRecognizer: onBeginningOfSpeech")
        }

        override fun onRmsChanged(rmsdB: Float) {}

        override fun onBufferReceived(buffer: ByteArray?) {}

        override fun onEndOfSpeech() {
            Napier.d("SpeechRecognizer: onEndOfSpeech")
        }

        override fun onError(error: Int) {
            val errorMessage = when (error) {
                SpeechRecognizer.ERROR_AUDIO -> "Audio recording error"
                SpeechRecognizer.ERROR_CLIENT -> "Client side error"
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Insufficient permissions"
                SpeechRecognizer.ERROR_NETWORK -> "Network error"
                SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Network timeout"
                SpeechRecognizer.ERROR_NO_MATCH -> "No speech match"
                SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "RecognitionService busy"
                SpeechRecognizer.ERROR_SERVER -> "Server error"
                SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech input timeout"
                else -> "Unknown error: $error"
            }
            Napier.w("SpeechRecognizer onError: $errorMessage ($error)")

            // Handle silence or recoverable errors by restarting continuous listening
            if (_isListening.value) {
                when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH,
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> {
                        // Harmless pause in speech: restart listening
                        mainHandler.postDelayed({
                            if (_isListening.value) {
                                restartListeningInternal()
                            }
                        }, 250)
                    }
                    SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> {
                        mainHandler.postDelayed({
                            if (_isListening.value) {
                                cancelAndRestart()
                            }
                        }, 500)
                    }
                    SpeechRecognizer.ERROR_CLIENT,
                    SpeechRecognizer.ERROR_AUDIO -> {
                        mainHandler.postDelayed({
                            if (_isListening.value) {
                                recreateAndStart()
                            }
                        }, 500)
                    }
                    else -> {
                        onErrorCallback?.invoke(error)
                        // Retry after a short pause if user hasn't explicitly stopped
                        mainHandler.postDelayed({
                            if (_isListening.value) {
                                restartListeningInternal()
                            }
                        }, 1000)
                    }
                }
            }
        }

        override fun onResults(results: Bundle?) {
            val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
            val resultText = matches?.firstOrNull()?.trim()
            Napier.d("SpeechRecognizer onResults: $resultText")

            _partialText.value = ""

            if (!resultText.isNullOrBlank()) {
                onFinalResult?.invoke(resultText)
            }

            // Continuous dictation: automatically keep listening if still active
            if (_isListening.value) {
                mainHandler.post {
                    restartListeningInternal()
                }
            }
        }

        override fun onPartialResults(partialResults: Bundle?) {
            val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
            val partial = matches?.firstOrNull()?.trim() ?: ""
            _partialText.value = partial
            if (partial.isNotBlank()) {
                onPartialResult?.invoke(partial)
            }
        }

        override fun onEvent(eventType: Int, params: Bundle?) {}
    }

    fun startListening(language: String = Locale.getDefault().toLanguageTag()) {
        activeLanguage = language
        mainHandler.post {
            if (_isListening.value) return@post

            // Route audio from Bluetooth if connected
            if (bluetoothMicManager.isBluetoothMicConnected.value) {
                bluetoothMicManager.routeAudioToBluetooth()
            }

            _isListening.value = true
            _partialText.value = ""

            ensureRecognizer()
            startListeningIntent()
        }
    }

    private fun startListeningIntent() {
        try {
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, activeLanguage)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                // Silence detection thresholds
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 3000L)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 2000L)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 1000L)
            }
            speechRecognizer?.startListening(intent)
            Napier.d("SpeechRecognizer: started listening (language=$activeLanguage)")
        } catch (e: Exception) {
            Napier.e("SpeechRecognizer: startListening error: ${e.message}")
        }
    }

    private fun restartListeningInternal() {
        if (!_isListening.value) return
        try {
            speechRecognizer?.cancel()
            startListeningIntent()
        } catch (e: Exception) {
            Napier.e("SpeechRecognizer: restart error: ${e.message}")
            recreateAndStart()
        }
    }

    private fun cancelAndRestart() {
        try {
            speechRecognizer?.cancel()
            startListeningIntent()
        } catch (e: Exception) {
            recreateAndStart()
        }
    }

    private fun recreateAndStart() {
        try {
            speechRecognizer?.destroy()
        } catch (e: Exception) {
            // ignore
        }
        speechRecognizer = null
        if (_isListening.value) {
            ensureRecognizer()
            startListeningIntent()
        }
    }

    private fun ensureRecognizer() {
        if (speechRecognizer == null) {
            speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
                setRecognitionListener(recognitionListener)
            }
        }
    }

    fun stopListening() {
        mainHandler.post {
            _isListening.value = false
            _partialText.value = ""
            try {
                speechRecognizer?.stopListening()
                speechRecognizer?.cancel()
            } catch (e: Exception) {
                Napier.e("SpeechRecognizer: stop error: ${e.message}")
            }
            bluetoothMicManager.clearBluetoothAudioRoute()
            Napier.d("SpeechRecognizer: stopped listening")
        }
    }

    fun destroy() {
        mainHandler.post {
            _isListening.value = false
            try {
                speechRecognizer?.destroy()
            } catch (e: Exception) {
                Napier.e("SpeechRecognizer: destroy error: ${e.message}")
            }
            speechRecognizer = null
            bluetoothMicManager.clearBluetoothAudioRoute()
        }
    }
}
