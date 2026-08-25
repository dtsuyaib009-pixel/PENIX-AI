package com.example.service

import android.content.Context
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import java.util.Locale

class TtsManager(
    context: Context,
    private val onSpeechDone: () -> Unit = {}
) : TextToSpeech.OnInitListener {

    private var tts: TextToSpeech? = null
    private var isInitialized = false

    init {
        tts = TextToSpeech(context.applicationContext, this)
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            isInitialized = true
            setupProgressListener()
            setLocaleForText("বাংলা")
        } else {
            Log.e("TtsManager", "TTS initialization failed with status $status")
        }
    }

    private fun setupProgressListener() {
        tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                Log.d("TtsManager", "TTS Started: $utteranceId")
            }

            override fun onDone(utteranceId: String?) {
                Log.d("TtsManager", "TTS Finished: $utteranceId")
                onSpeechDone()
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                Log.e("TtsManager", "TTS Error: $utteranceId")
                onSpeechDone()
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                Log.e("TtsManager", "TTS Error code: $errorCode")
                onSpeechDone()
            }
        })
    }

    fun speak(text: String, rate: Float = 1.0f, pitch: Float = 1.0f) {
        if (!isInitialized || text.isBlank()) {
            onSpeechDone()
            return
        }

        setLocaleForText(text)
        tts?.setSpeechRate(rate)
        tts?.setPitch(pitch)

        val params = Bundle()
        val utteranceId = "utterance_${System.currentTimeMillis()}"
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, params, utteranceId)
    }

    fun stop() {
        tts?.stop()
    }

    fun shutdown() {
        tts?.stop()
        tts?.shutdown()
        tts = null
    }

    private fun setLocaleForText(text: String) {
        val hasBengali = text.any { it in '\u0980'..'\u09FF' }
        if (hasBengali) {
            val banglaLocale = Locale("bn", "BD")
            val result = tts?.setLanguage(banglaLocale)
            if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                // Fallback to India Bengali or Default
                val banglaIn = Locale("bn", "IN")
                if (tts?.setLanguage(banglaIn) == TextToSpeech.LANG_NOT_SUPPORTED) {
                    tts?.language = Locale.getDefault()
                }
            }
        } else {
            tts?.setLanguage(Locale.US)
        }
    }
}
