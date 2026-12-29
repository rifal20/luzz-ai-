package com.example.services

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.example.data.VoiceAssistantState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID

private const val TAG = "VoiceAssistantMgr"

class VoiceAssistantManager(
    context: Context,
    private val onFinalTranscript: (String) -> Unit
) : TextToSpeech.OnInitListener {

    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private var speechRecognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var speechRate = 1.0f

    private val _voiceState = MutableStateFlow(VoiceAssistantState.IDLE)
    val voiceState: StateFlow<VoiceAssistantState> = _voiceState.asStateFlow()

    private val _partialText = MutableStateFlow("")
    val partialText: StateFlow<String> = _partialText.asStateFlow()

    private val _rmsLevel = MutableStateFlow(0f)
    val rmsLevel: StateFlow<Float> = _rmsLevel.asStateFlow()

    private val _voiceError = MutableStateFlow<String?>(null)
    val voiceError: StateFlow<String?> = _voiceError.asStateFlow()

    init {
        try {
            tts = TextToSpeech(appContext, this)
        } catch (e: Exception) {
            Log.e(TAG, "TTS initialization error", e)
        }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val idLocale = Locale.forLanguageTag("id-ID")
            val result = tts?.setLanguage(idLocale)
            if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                tts?.language = Locale.getDefault()
            }
            tts?.setSpeechRate(speechRate)
            tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {
                    _voiceState.value = VoiceAssistantState.SPEAKING
                }

                override fun onDone(utteranceId: String?) {
                    if (_voiceState.value == VoiceAssistantState.SPEAKING) {
                        _voiceState.value = VoiceAssistantState.IDLE
                    }
                    onSpeechFinishedCallback?.invoke()
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    if (_voiceState.value == VoiceAssistantState.SPEAKING) {
                        _voiceState.value = VoiceAssistantState.IDLE
                    }
                }
            })
            ttsReady = true
        }
    }

    private var onSpeechFinishedCallback: (() -> Unit)? = null

    fun setSpeechRate(rate: Float) {
        speechRate = rate.coerceIn(0.5f, 2.0f)
        tts?.setSpeechRate(speechRate)
    }

    fun setThinking() {
        _voiceState.value = VoiceAssistantState.THINKING
        _rmsLevel.value = 0.2f
    }

    fun setIdle() {
        _voiceState.value = VoiceAssistantState.IDLE
        _rmsLevel.value = 0f
    }

    fun clearError() {
        _voiceError.value = null
    }

    fun startListening() {
        mainHandler.post {
            // Interrupt AI speaking if user starts talking
            stopSpeaking()
            _voiceError.value = null
            _partialText.value = ""

            if (!SpeechRecognizer.isRecognitionAvailable(appContext)) {
                _voiceError.value = "Layanan pengenalan suara belum tersedia di perangkat ini."
                _voiceState.value = VoiceAssistantState.IDLE
                return@post
            }

            try {
                speechRecognizer?.destroy()
                speechRecognizer = SpeechRecognizer.createSpeechRecognizer(appContext).apply {
                    setRecognitionListener(object : RecognitionListener {
                        override fun onReadyForSpeech(params: Bundle?) {
                            _voiceState.value = VoiceAssistantState.LISTENING
                        }

                        override fun onBeginningOfSpeech() {
                            _voiceState.value = VoiceAssistantState.LISTENING
                        }

                        override fun onRmsChanged(rmsdB: Float) {
                            val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                            _rmsLevel.value = normalized
                        }

                        override fun onBufferReceived(buffer: ByteArray?) = Unit

                        override fun onEndOfSpeech() {
                            _rmsLevel.value = 0f
                            if (_voiceState.value == VoiceAssistantState.LISTENING) {
                                _voiceState.value = VoiceAssistantState.THINKING
                            }
                        }

                        override fun onError(error: Int) {
                            _rmsLevel.value = 0f
                            _voiceState.value = VoiceAssistantState.IDLE
                            _voiceError.value = when (error) {
                                SpeechRecognizer.ERROR_AUDIO -> "Gagal merekam audio mikrofon."
                                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Izin mikrofon belum diberikan."
                                SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                                    "Koneksi pengenalan suara bermasalah."
                                SpeechRecognizer.ERROR_NO_MATCH -> "Suara belum terdengar jelas. Silakan ulangi."
                                SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Tidak ada suara yang terdeteksi."
                                SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Pengenalan suara sedang sibuk."
                                else -> "Pengenalan suara berhenti (kode $error)."
                            }
                        }

                        override fun onResults(results: Bundle?) {
                            _rmsLevel.value = 0f
                            val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            val text = matches?.firstOrNull().orEmpty().trim()
                            _partialText.value = text
                            if (text.isNotBlank()) {
                                _voiceState.value = VoiceAssistantState.THINKING
                                onFinalTranscript(text)
                            } else {
                                _voiceState.value = VoiceAssistantState.IDLE
                            }
                        }

                        override fun onPartialResults(partialResults: Bundle?) {
                            val partial = partialResults
                                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                                ?.firstOrNull()
                                .orEmpty()
                            if (partial.isNotBlank()) {
                                _partialText.value = partial
                            }
                        }

                        override fun onEvent(eventType: Int, params: Bundle?) = Unit
                    })
                }

                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, "id-ID")
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "id-ID")
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                }
                speechRecognizer?.startListening(intent)
            } catch (e: Exception) {
                Log.e(TAG, "SpeechRecognizer error", e)
                _voiceError.value = "Tidak dapat memulai mikrofon: ${e.localizedMessage}"
                _voiceState.value = VoiceAssistantState.IDLE
            }
        }
    }

    fun stopListening() {
        mainHandler.post {
            runCatching { speechRecognizer?.stopListening() }
            _rmsLevel.value = 0f
            if (_voiceState.value == VoiceAssistantState.LISTENING) {
                _voiceState.value = VoiceAssistantState.IDLE
            }
        }
    }

    fun speak(text: String, onFinished: (() -> Unit)? = null) {
        if (!ttsReady || text.isBlank()) {
            onFinished?.invoke()
            return
        }
        onSpeechFinishedCallback = onFinished
        val cleanText = text
            .replace(Regex("[*_`#]"), "")
            .replace(Regex("\\s+"), " ")
            .trim()
        val id = UUID.randomUUID().toString()
        _voiceState.value = VoiceAssistantState.SPEAKING
        tts?.setSpeechRate(speechRate)
        tts?.speak(cleanText, TextToSpeech.QUEUE_FLUSH, null, id)
    }

    fun stopSpeaking() {
        onSpeechFinishedCallback = null
        runCatching { tts?.stop() }
        if (_voiceState.value == VoiceAssistantState.SPEAKING) {
            _voiceState.value = VoiceAssistantState.IDLE
        }
    }

    fun release() {
        mainHandler.post {
            runCatching { speechRecognizer?.destroy() }
            speechRecognizer = null
            runCatching { tts?.stop() }
            runCatching { tts?.shutdown() }
            tts = null
            ttsReady = false
        }
    }
}
