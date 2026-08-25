package com.example.ui

import android.app.Application
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.models.AssistantNote
import com.example.data.models.AssistantSettings
import com.example.data.models.AssistantState
import com.example.data.models.BatteryInfo
import com.example.data.models.DeviceActionType
import com.example.data.models.ParsedCommand
import com.example.data.models.VoiceInteraction
import com.example.service.DeviceActionManager
import com.example.service.GeminiApiService
import com.example.service.TtsManager
import com.example.service.VoiceRecognitionManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class AssistantViewModel(application: Application) : AndroidViewModel(application) {

    private val deviceActionManager = DeviceActionManager(application)
    private val geminiService = GeminiApiService()
    private val mainHandler = Handler(Looper.getMainLooper())

    private var ttsManager: TtsManager? = null
    private var voiceRecognitionManager: VoiceRecognitionManager? = null

    private val _assistantState = MutableStateFlow(AssistantState.IDLE)
    val assistantState: StateFlow<AssistantState> = _assistantState.asStateFlow()

    private val _currentQuery = MutableStateFlow("")
    val currentQuery: StateFlow<String> = _currentQuery.asStateFlow()

    private val _lastAiResponse = MutableStateFlow("নমস্কার! আমি পেনিস এআই সহকারী। আপনার ফোন নিয়ন্ত্রণ করতে যেকোনো কথা বলুন।")
    val lastAiResponse: StateFlow<String> = _lastAiResponse.asStateFlow()

    private val _interactions = MutableStateFlow<List<VoiceInteraction>>(emptyList())
    val interactions: StateFlow<List<VoiceInteraction>> = _interactions.asStateFlow()

    private val _notes = MutableStateFlow<List<AssistantNote>>(emptyList())
    val notes: StateFlow<List<AssistantNote>> = _notes.asStateFlow()

    private val _settings = MutableStateFlow(AssistantSettings())
    val settings: StateFlow<AssistantSettings> = _settings.asStateFlow()

    private val _batteryInfo = MutableStateFlow(BatteryInfo(100, false, "ব্যাটারি প্রস্তুত"))
    val batteryInfo: StateFlow<BatteryInfo> = _batteryInfo.asStateFlow()

    private val _isFlashlightOn = MutableStateFlow(false)
    val isFlashlightOn: StateFlow<Boolean> = _isFlashlightOn.asStateFlow()

    private val _audioAmplitude = MutableStateFlow(0f)
    val audioAmplitude: StateFlow<Float> = _audioAmplitude.asStateFlow()

    private val _statusMessage = MutableStateFlow("কথা বলতে প্রস্তুত")
    val statusMessage: StateFlow<String> = _statusMessage.asStateFlow()

    init {
        initTts()
        initVoiceRecognition()
        refreshBattery()
        seedInitialInteractions()
    }

    private fun initTts() {
        ttsManager = TtsManager(getApplication()) {
            // Callback when AI finishes speaking
            viewModelScope.launch {
                _assistantState.value = AssistantState.IDLE
                _statusMessage.value = "কথা শুনছি..."

                // If Hands-Free Touchless Auto-Listen Mode is enabled, automatically resume listening!
                if (_settings.value.handsFreeMode) {
                    delay(750)
                    startListening()
                }
            }
        }
    }

    private fun initVoiceRecognition() {
        voiceRecognitionManager = VoiceRecognitionManager(
            context = getApplication(),
            onResultRecognized = { text ->
                handleSpokenInput(text)
            },
            onSpeechStateChanged = { listening ->
                if (listening) {
                    _assistantState.value = AssistantState.LISTENING
                    _statusMessage.value = "শুনছি... বলুন"
                }
            },
            onErrorOccurred = { error ->
                _assistantState.value = AssistantState.IDLE
                _statusMessage.value = error

                // In hands-free mode, if silence timeout occurred, restart listening gently
                if (_settings.value.handsFreeMode && (error.contains("শোনা যায়নি") || error.contains("টাইমআউট"))) {
                    viewModelScope.launch {
                        delay(1500)
                        if (_assistantState.value == AssistantState.IDLE && _settings.value.handsFreeMode) {
                            startListening()
                        }
                    }
                }
            }
        )

        // Propagate live audio amplitude to UI visualizer
        viewModelScope.launch {
            voiceRecognitionManager?.rmsAmplitude?.collect { amp ->
                if (_assistantState.value == AssistantState.LISTENING) {
                    _audioAmplitude.value = amp
                }
            }
        }
    }

    fun startListening() {
        if (_assistantState.value == AssistantState.SPEAKING) {
            ttsManager?.stop()
        }
        _assistantState.value = AssistantState.LISTENING
        _statusMessage.value = "শুনছি... বলুন"
        voiceRecognitionManager?.startListening(_settings.value.preferredLanguage)
    }

    fun stopListening() {
        voiceRecognitionManager?.stopListening()
        _assistantState.value = AssistantState.IDLE
        _statusMessage.value = "কথা বলা বন্ধ হয়েছে"
        _audioAmplitude.value = 0f
    }

    fun handleSpokenInput(text: String) {
        if (text.isBlank()) return
        _currentQuery.value = text
        processCommand(text)
    }

    fun sendTextCommand(text: String) {
        if (text.isBlank()) return
        _currentQuery.value = text
        processCommand(text)
    }

    private fun processCommand(userText: String) {
        viewModelScope.launch {
            _assistantState.value = AssistantState.THINKING
            _statusMessage.value = "কমান্ড বিশ্লেষণ করা হচ্ছে..."

            val parsed = geminiService.processUserSpeech(userText)

            _assistantState.value = AssistantState.EXECUTING
            _statusMessage.value = "কমান্ড নির্বাহ হচ্ছে..."

            var actionResult = ""
            if (parsed.actionType != DeviceActionType.NONE) {
                actionResult = deviceActionManager.executeCommand(parsed)
                _isFlashlightOn.value = deviceActionManager.isFlashlightActive()
            }

            // If action was TAKE_NOTE, save note
            if (parsed.actionType == DeviceActionType.TAKE_NOTE) {
                val noteText = parsed.targetParam.ifBlank { userText }
                _notes.update { listOf(AssistantNote(text = noteText)) + it }
            }

            val spokenResponse = if (actionResult.isNotBlank() && parsed.actionType != DeviceActionType.NONE) {
                if (parsed.speechResponse.isNotBlank()) parsed.speechResponse else actionResult
            } else {
                parsed.speechResponse
            }

            _lastAiResponse.value = spokenResponse

            val interaction = VoiceInteraction(
                userQuery = userText,
                aiResponse = spokenResponse,
                actionType = parsed.actionType,
                actionParam = parsed.targetParam,
                actionExecutionResult = actionResult.ifBlank { null },
                isSuccess = true
            )

            _interactions.update { listOf(interaction) + it }

            // Speak response via TTS
            if (_settings.value.voiceFeedbackEnabled) {
                _assistantState.value = AssistantState.SPEAKING
                _statusMessage.value = "উত্তর প্রদান করা হচ্ছে..."
                ttsManager?.speak(
                    text = spokenResponse,
                    rate = _settings.value.speechRate,
                    pitch = _settings.value.speechPitch
                )
            } else {
                _assistantState.value = AssistantState.IDLE
                _statusMessage.value = "সম্পন্ন"
                if (_settings.value.handsFreeMode) {
                    delay(1000)
                    startListening()
                }
            }

            refreshBattery()
        }
    }

    fun toggleHandsFreeMode(enabled: Boolean) {
        _settings.update { it.copy(handsFreeMode = enabled) }
        if (enabled) {
            _statusMessage.value = "হ্যান্ডস-ফ্রি মোড সক্রিয়"
            startListening()
        } else {
            stopListening()
            _statusMessage.value = "হ্যান্ডস-ফ্রি মোড বন্ধ"
        }
    }

    fun toggleVoiceFeedback(enabled: Boolean) {
        _settings.update { it.copy(voiceFeedbackEnabled = enabled) }
    }

    fun updateLanguage(langCode: String) {
        _settings.update { it.copy(preferredLanguage = langCode) }
    }

    fun updateSpeechRate(rate: Float) {
        _settings.update { it.copy(speechRate = rate) }
    }

    fun updateSpeechPitch(pitch: Float) {
        _settings.update { it.copy(speechPitch = pitch) }
    }

    fun repeatSpeech(text: String) {
        _assistantState.value = AssistantState.SPEAKING
        ttsManager?.speak(
            text = text,
            rate = _settings.value.speechRate,
            pitch = _settings.value.speechPitch
        )
    }

    fun toggleFlashlight() {
        val newState = !_isFlashlightOn.value
        val res = deviceActionManager.toggleFlashlight(newState)
        _isFlashlightOn.value = deviceActionManager.isFlashlightActive()
        _lastAiResponse.value = res
        if (_settings.value.voiceFeedbackEnabled) {
            ttsManager?.speak(res)
        }
    }

    fun refreshBattery() {
        _batteryInfo.value = deviceActionManager.getBatteryStatus()
    }

    fun deleteInteraction(id: String) {
        _interactions.update { list -> list.filterNot { it.id == id } }
    }

    fun clearAllHistory() {
        _interactions.value = emptyList()
    }

    fun deleteNote(id: String) {
        _notes.update { list -> list.filterNot { it.id == id } }
    }

    private fun seedInitialInteractions() {
        _interactions.value = listOf(
            VoiceInteraction(
                userQuery = "পেনিস, তুমি কী কী করতে পারো?",
                aiResponse = "আমি আপনার ফোন হ্যান্ডস-ফ্রি নিয়ন্ত্রণ করতে পারি! যেমন: টর্চ জ্বালানো, ইউটিউব বা যেকোনো অ্যাপ খোলা, কল ডায়াল করা, গান বাজানো, টাইমার দেওয়া এবং যেকোনো প্রশ্নের উত্তর দেওয়া।",
                actionType = DeviceActionType.NONE
            )
        )
    }

    override fun onCleared() {
        super.onCleared()
        voiceRecognitionManager?.destroy()
        ttsManager?.shutdown()
    }
}
