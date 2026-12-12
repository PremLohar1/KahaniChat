package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.InlineDataPart
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.Voice
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.util.Locale
import kotlin.coroutines.coroutineContext

private const val TAG = "VoicePlayerManager"
private const val TTS_MODEL_NAME = "gemini-3.1-flash-tts-preview"
private const val FEMALE_VOICE_NAME = "Aoede" // Warm, smooth, natural conversational woman's voice
private const val TTS_TIMEOUT_MS = 22_000L

class VoicePlayerManager(context: Context) {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _playingMessageId = MutableStateFlow<String?>(null)
    val playingMessageId: StateFlow<String?> = _playingMessageId.asStateFlow()

    private val _loadingMessageId = MutableStateFlow<String?>(null)
    val loadingMessageId: StateFlow<String?> = _loadingMessageId.asStateFlow()

    private val _voiceError = MutableStateFlow<String?>(null)
    val voiceError: StateFlow<String?> = _voiceError.asStateFlow()

    private data class CachedAudio(val pcmBytes: ByteArray, val sampleRate: Int)
    private val audioCache = object : LinkedHashMap<String, CachedAudio>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, CachedAudio>?): Boolean = size > 15
    }

    @OptIn(PublicPreviewAPI::class)
    private val ttsModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = TTS_MODEL_NAME,
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.AUDIO)
                speechConfig = SpeechConfig(Voice(FEMALE_VOICE_NAME))
            }
        )
    }

    private var activeJob: Job? = null
    private var activeTrack: AudioTrack? = null
    private var localTts: TextToSpeech? = null
    private var localTtsReady = false

    private fun ensureLocalTtsInitialized(onReady: () -> Unit) {
        if (localTts != null && localTtsReady) {
            onReady()
            return
        }
        if (localTts == null) {
            localTts = TextToSpeech(appContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    localTtsReady = true
                    configureSmoothFemaleLocalVoice(localTts)
                    onReady()
                }
            }
        }
    }

    private fun configureSmoothFemaleLocalVoice(tts: TextToSpeech?) {
        if (tts == null) return
        val hiIn = Locale.forLanguageTag("hi-IN")
        val enIn = Locale.forLanguageTag("en-IN")
        val langResult = tts.setLanguage(hiIn)
        if (langResult == TextToSpeech.LANG_MISSING_DATA || langResult == TextToSpeech.LANG_NOT_SUPPORTED) {
            tts.setLanguage(enIn)
        }
        // Prefer natural local female voice if present on device
        val preferredVoice = tts.voices?.firstOrNull { voice ->
            val name = voice.name.lowercase()
            val localeMatch = voice.locale.language in listOf("hi", "en")
            val femaleHint = "female" in name || "hie" in name || "hid" in name || "iob" in name ||
                "sfg" in name || "end" in name || "en-in-x-enc" in name || "hi-in-x-hia" in name
            localeMatch && femaleHint && !voice.isNetworkConnectionRequired
        } ?: tts.voices?.firstOrNull { voice ->
            val name = voice.name.lowercase()
            voice.locale.language in listOf("hi", "en") && ("female" in name || "hie" in name || "iob" in name)
        }
        if (preferredVoice != null) {
            tts.voice = preferredVoice
        }
        tts.setSpeechRate(0.94f)
        tts.setPitch(1.04f)
    }

    fun clearError() {
        _voiceError.value = null
    }

    fun toggleListen(messageId: String, rawText: String) {
        if (_playingMessageId.value == messageId || _loadingMessageId.value == messageId) {
            stop()
            return
        }
        stop()

        val cleanedText = prepareSpeakableText(rawText)
        if (cleanedText.isBlank()) return

        _voiceError.value = null
        _loadingMessageId.value = messageId

        activeJob = scope.launch {
            try {
                val cached = audioCache[messageId]
                val audio = if (cached != null) {
                    cached
                } else {
                    val generated = synthesizeWithGeminiTts(cleanedText)
                    audioCache[messageId] = generated
                    generated
                }

                _loadingMessageId.value = null
                _playingMessageId.value = messageId
                playPcmAudio(audio.pcmBytes, audio.sampleRate)
                if (_playingMessageId.value == messageId) {
                    _playingMessageId.value = null
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Gemini TTS failed, falling back to smooth local voice", e)
                _loadingMessageId.value = null
                playWithLocalFemaleTts(messageId, cleanedText)
            }
        }
    }

    fun stop() {
        activeJob?.cancel()
        activeJob = null
        runCatching {
            activeTrack?.pause()
            activeTrack?.flush()
            activeTrack?.stop()
            activeTrack?.release()
        }
        activeTrack = null
        runCatching { localTts?.stop() }
        _loadingMessageId.value = null
        _playingMessageId.value = null
    }

    fun release() {
        stop()
        runCatching { localTts?.shutdown() }
        localTts = null
        localTtsReady = false
        scope.cancel()
    }

    private suspend fun synthesizeWithGeminiTts(text: String): CachedAudio {
        val directorPrompt = """
            Speak the following Hinglish story message in a very smooth, warm, natural, expressive woman's voice—conversational and gentle with realistic pauses, never robotic:

            $text
        """.trimIndent()

        val response = withTimeout(TTS_TIMEOUT_MS) {
            ttsModel.generateContent(directorPrompt)
        }

        val audioPart = response.candidates
            .firstOrNull()
            ?.content
            ?.parts
            ?.filterIsInstance<InlineDataPart>()
            ?.firstOrNull { it.mimeType.startsWith("audio/", ignoreCase = true) }
            ?: throw IllegalStateException("No audio returned by voice model.")

        val rawBytes = audioPart.inlineData
        if (rawBytes.isEmpty()) throw IllegalStateException("Audio payload was empty.")

        val sampleRate = parseSampleRate(audioPart.mimeType)
        val pcmBytes = stripWavHeaderIfPresent(rawBytes)
        return CachedAudio(pcmBytes = pcmBytes, sampleRate = sampleRate)
    }

    private suspend fun playPcmAudio(pcmBytes: ByteArray, sampleRate: Int) = withContext(Dispatchers.IO) {
        val minBufSize = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        ).coerceAtLeast(4096)

        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setTransferMode(AudioTrack.MODE_STREAM)
            .setBufferSizeInBytes(minBufSize * 2)
            .build()

        activeTrack = track
        try {
            track.play()
            var offset = 0
            val chunkSize = minBufSize
            while (offset < pcmBytes.size) {
                coroutineContext.ensureActive()
                val toWrite = minOf(chunkSize, pcmBytes.size - offset)
                val written = track.write(pcmBytes, offset, toWrite, AudioTrack.WRITE_BLOCKING)
                if (written <= 0) break
                offset += written
            }
            // Wait slightly so tail buffers flush cleanly
            track.stop()
        } finally {
            runCatching { track.release() }
            if (activeTrack === track) activeTrack = null
        }
    }

    private fun playWithLocalFemaleTts(messageId: String, cleanedText: String) {
        ensureLocalTtsInitialized {
            val tts = localTts ?: return@ensureLocalTtsInitialized
            _playingMessageId.value = messageId
            tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {}
                override fun onDone(utteranceId: String?) {
                    scope.launch {
                        if (_playingMessageId.value == messageId) {
                            _playingMessageId.value = null
                        }
                    }
                }
                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    scope.launch {
                        if (_playingMessageId.value == messageId) {
                            _playingMessageId.value = null
                        }
                    }
                }
            })
            val res = tts.speak(cleanedText, TextToSpeech.QUEUE_FLUSH, null, messageId)
            if (res != TextToSpeech.SUCCESS) {
                _playingMessageId.value = null
                _voiceError.value = "Unable to play voice audio right now."
            }
        }
    }

    private fun prepareSpeakableText(raw: String): String {
        val withThoughtPauses = Regex("\\*([^*]+)\\*").replace(raw) { m ->
            val inner = m.groupValues[1].trim().trimEnd('.', ',', ';')
            if (inner.isBlank()) "" else "$inner. "
        }
        return withThoughtPauses
            .replace("*", "")
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(1500)
    }

    private fun parseSampleRate(mimeType: String): Int {
        val match = Regex("rate=(\\d+)").find(mimeType)
        return match?.groupValues?.getOrNull(1)?.toIntOrNull()?.coerceIn(8000, 48000) ?: 24000
    }

    private fun stripWavHeaderIfPresent(bytes: ByteArray): ByteArray {
        if (bytes.size > 44 &&
            bytes[0] == 'R'.code.toByte() &&
            bytes[1] == 'I'.code.toByte() &&
            bytes[2] == 'F'.code.toByte() &&
            bytes[3] == 'F'.code.toByte()
        ) {
            return bytes.copyOfRange(44, bytes.size)
        }
        return bytes
    }
}
