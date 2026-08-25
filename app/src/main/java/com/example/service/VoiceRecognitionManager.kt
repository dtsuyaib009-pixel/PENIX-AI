package com.example.service

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

class VoiceRecognitionManager(
    private val context: Context,
    private val onResultRecognized: (String) -> Unit,
    private val onSpeechStateChanged: (Boolean) -> Unit,
    private val onErrorOccurred: (String) -> Unit
) {

    private var speechRecognizer: SpeechRecognizer? = null
    private val handler = Handler(Looper.getMainLooper())

    private val _rmsAmplitude = MutableStateFlow(0f)
    val rmsAmplitude: StateFlow<Float> = _rmsAmplitude.asStateFlow()

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private var currentLanguage = "bn-BD"

    init {
        initRecognizer()
    }

    private fun initRecognizer() {
        handler.post {
            if (SpeechRecognizer.isRecognitionAvailable(context)) {
                speechRecognizer?.destroy()
                speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
                    setRecognitionListener(createListener())
                }
            } else {
                Log.w("VoiceRecognitionManager", "Speech recognition not available on device")
            }
        }
    }

    private fun createListener(): RecognitionListener {
        return object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                _isListening.value = true
                onSpeechStateChanged(true)
            }

            override fun onBeginningOfSpeech() {
                _isListening.value = true
            }

            override fun onRmsChanged(rmsdB: Float) {
                // Normalize rmsdB (typically -2 to 10) to 0.0 .. 1.0
                val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                _rmsAmplitude.value = normalized
            }

            override fun onBufferReceived(buffer: ByteArray?) {}

            override fun onEndOfSpeech() {
                _isListening.value = false
                _rmsAmplitude.value = 0f
            }

            override fun onError(error: Int) {
                _isListening.value = false
                _rmsAmplitude.value = 0f
                onSpeechStateChanged(false)

                val errorMsg = when (error) {
                    SpeechRecognizer.ERROR_AUDIO -> "অডিও রেকর্ডিং ত্রুটি"
                    SpeechRecognizer.ERROR_CLIENT -> "ক্লায়েন্ট ত্রুটি"
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "মাইক্রোফোন অনুমতি প্রয়োজন"
                    SpeechRecognizer.ERROR_NETWORK -> "ইন্টারনেট সংযোগ সমস্যা"
                    SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "নেটওয়ার্ক টাইমআউট"
                    SpeechRecognizer.ERROR_NO_MATCH -> "কথা স্পষ্ট শোনা যায়নি"
                    SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "রিকগনাইজার ব্যস্ত আছে"
                    SpeechRecognizer.ERROR_SERVER -> "সার্ভার ত্রুটি"
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "কোনো কথা শোনা যায়নি"
                    else -> "ভয়েস রিকগনিশন ত্রুটি ($error)"
                }
                Log.w("VoiceRecognitionManager", "Speech error: $errorMsg ($error)")
                onErrorOccurred(errorMsg)
            }

            override fun onResults(results: Bundle?) {
                _isListening.value = false
                _rmsAmplitude.value = 0f
                onSpeechStateChanged(false)

                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val spokenText = matches?.firstOrNull()?.trim() ?: ""
                if (spokenText.isNotBlank()) {
                    onResultRecognized(spokenText)
                } else {
                    onErrorOccurred("কথা পাওয়া যায়নি")
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val partialText = matches?.firstOrNull() ?: ""
                if (partialText.isNotBlank()) {
                    _rmsAmplitude.value = 0.6f
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        }
    }

    fun startListening(languageCode: String = currentLanguage) {
        currentLanguage = languageCode
        handler.post {
            try {
                if (speechRecognizer == null) {
                    initRecognizer()
                }

                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageCode)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, languageCode)
                    putExtra(RecognizerIntent.EXTRA_ONLY_RETURN_LANGUAGE_PREFERENCE, languageCode)
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                    putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
                }

                speechRecognizer?.startListening(intent)
                _isListening.value = true
            } catch (e: Exception) {
                Log.e("VoiceRecognitionManager", "Error starting listening", e)
                _isListening.value = false
                onErrorOccurred("ভয়েস রিকগনিশন শুরু করা যায়নি: ${e.message}")
            }
        }
    }

    fun stopListening() {
        handler.post {
            try {
                speechRecognizer?.stopListening()
            } catch (e: Exception) {
                Log.e("VoiceRecognitionManager", "Error stopping listening", e)
            }
            _isListening.value = false
            _rmsAmplitude.value = 0f
        }
    }

    fun cancel() {
        handler.post {
            try {
                speechRecognizer?.cancel()
            } catch (e: Exception) {
                Log.e("VoiceRecognitionManager", "Error canceling listening", e)
            }
            _isListening.value = false
            _rmsAmplitude.value = 0f
        }
    }

    fun destroy() {
        handler.post {
            try {
                speechRecognizer?.destroy()
                speechRecognizer = null
            } catch (e: Exception) {
                Log.e("VoiceRecognitionManager", "Error destroying speech recognizer", e)
            }
        }
    }
}
