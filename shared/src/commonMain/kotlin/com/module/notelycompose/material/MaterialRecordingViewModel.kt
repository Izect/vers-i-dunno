package com.module.notelycompose.material

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.module.notelycompose.modelDownloader.ModelSelection
import com.module.notelycompose.onboarding.data.PreferencesRepository
import com.module.notelycompose.platform.Transcriber
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MaterialRecordingUiState(
    val isRecording: Boolean = false,
    val transcribedText: String = "",
    val parsedMaterial: MaterialItem? = null,
    val progress: Int = 0,
    val hasError: Boolean = false
)

class MaterialRecordingViewModel(
    private val transcriber: Transcriber,
    private val preferencesRepository: PreferencesRepository,
    private val modelSelection: ModelSelection
) : ViewModel() {

    private val _uiState = MutableStateFlow(MaterialRecordingUiState())
    val uiState: StateFlow<MaterialRecordingUiState> = _uiState

    init {
        viewModelScope.launch(Dispatchers.IO) {
            val modelFileName = modelSelection.getSelectedModel()
            transcriber.initialize(modelFileName.name)
        }
    }

    fun requestPermission() {
        viewModelScope.launch {
            transcriber.requestRecordingPermission()
        }
    }

    fun startRecording(audioPath: String) {
        viewModelScope.launch(Dispatchers.Default) {
            if (transcriber.hasRecordingPermission()) {
                _uiState.update { it.copy(isRecording = true, transcribedText = "", parsedMaterial = null) }
                val lang = preferencesRepository.getDefaultTranscriptionLanguage().first()

                transcriber.start(
                    filePath = audioPath,
                    language = lang,
                    onProgress = { progress ->
                        _uiState.update { it.copy(progress = progress) }
                    },
                    onNewSegment = { _, _, text ->
                        val currentText = "${_uiState.value.transcribedText} $text".trim()
                        val parsed = MaterialSpeechParser.parse(currentText)
                        _uiState.update {
                            it.copy(
                                transcribedText = currentText,
                                parsedMaterial = parsed
                            )
                        }
                    },
                    onComplete = {
                        _uiState.update { it.copy(isRecording = false) }
                    },
                    onError = {
                        _uiState.update { it.copy(isRecording = false, hasError = true) }
                    }
                )
            }
        }
    }

    fun stopRecording() {
        _uiState.update { it.copy(isRecording = false) }
        viewModelScope.launch {
            transcriber.stop()
        }
    }

    override fun onCleared() {
        stopRecording()
    }
}
