package com.example.ai

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaPlayer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import android.util.LruCache
import com.google.firebase.Firebase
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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.File
import java.util.Locale

private const val TAG = "JapaneseAudioPlayer"
private const val TTS_TIMEOUT_MS = 12_000L
private const val DEFAULT_PCM_RATE = 24_000

sealed interface AudioPlaybackState {
    data object Idle : AudioPlaybackState
    data class Loading(val wordKey: String) : AudioPlaybackState
    data class Playing(val wordKey: String, val usedFallback: Boolean = false) : AudioPlaybackState
}

private data class CachedAudio(
    val bytes: ByteArray,
    val mimeType: String
)

@OptIn(PublicPreviewAPI::class)
class JapaneseAudioPlayer(context: Context) {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val audioCache = LruCache<String, CachedAudio>(40)

    private val _state = MutableStateFlow<AudioPlaybackState>(AudioPlaybackState.Idle)
    val state: StateFlow<AudioPlaybackState> = _state.asStateFlow()

    private var currentJob: Job? = null
    private var mediaPlayer: MediaPlayer? = null
    private var audioTrack: AudioTrack? = null

    private var androidTts: TextToSpeech? = null
    private var isAndroidTtsReady = false

    private val geminiTtsModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.1-flash-tts-preview",
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.AUDIO)
                speechConfig = SpeechConfig(voice = Voice("Kore"))
            }
        )
    }

    init {
        initAndroidFallbackTts()
    }

    private fun initAndroidFallbackTts() {
        try {
            androidTts = TextToSpeech(appContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    val result = androidTts?.setLanguage(Locale.JAPAN)
                    isAndroidTtsReady = result != TextToSpeech.LANG_MISSING_DATA &&
                        result != TextToSpeech.LANG_NOT_SUPPORTED
                    androidTts?.setSpeechRate(0.92f)
                    androidTts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) {}
                        override fun onDone(utteranceId: String?) {
                            scope.launch {
                                if (_state.value is AudioPlaybackState.Playing) {
                                    _state.value = AudioPlaybackState.Idle
                                }
                            }
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) {
                            scope.launch {
                                _state.value = AudioPlaybackState.Idle
                            }
                        }
                    })
                } else {
                    isAndroidTtsReady = false
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Android fallback TextToSpeech unavailable", e)
        }
    }

    fun wordKey(japanese: String, kana: String): String = "$japanese|$kana"

    fun playPronunciation(japanese: String, kana: String) {
        val key = wordKey(japanese, kana)
        currentJob?.cancel()
        stopActivePlayback()

        currentJob = scope.launch {
            val cached = audioCache.get(key)
            if (cached != null) {
                playAudioBytes(key, cached)
                return@launch
            }

            _state.value = AudioPlaybackState.Loading(key)
            val generated = try {
                fetchGeminiTtsAudio(japanese, kana)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Gemini TTS failed for '$japanese', falling back to device TTS", e)
                null
            }

            if (generated != null) {
                audioCache.put(key, generated)
                playAudioBytes(key, generated)
            } else {
                playFallbackDeviceTts(key, kana.ifBlank { japanese })
            }
        }
    }

    private suspend fun fetchGeminiTtsAudio(japanese: String, kana: String): CachedAudio? =
        withTimeout(TTS_TIMEOUT_MS) {
            val spokenTarget = if (kana.isNotBlank() && kana != japanese) {
                "$japanese ($kana)"
            } else {
                japanese
            }
            val prompt = "Pronounce this Japanese vocabulary word clearly and naturally in Japanese only, without extra commentary: $spokenTarget"
            val response = geminiTtsModel.generateContent(prompt)
            for (candidate in response.candidates) {
                for (part in candidate.content.parts) {
                    if (part is InlineDataPart && part.mimeType.startsWith("audio/", ignoreCase = true)) {
                        if (part.inlineData.isNotEmpty()) {
                            return@withTimeout CachedAudio(
                                bytes = part.inlineData,
                                mimeType = part.mimeType
                            )
                        }
                    }
                }
            }
            null
        }

    private suspend fun playAudioBytes(key: String, audio: CachedAudio) {
        val mime = audio.mimeType.lowercase(Locale.ROOT)
        if (mime.contains("pcm") || mime.contains("l16")) {
            playPcmBytes(key, audio.bytes, parseSampleRate(mime))
        } else {
            playEncodedAudioBytes(key, audio.bytes, mime)
        }
    }

    private fun parseSampleRate(mimeType: String): Int {
        val match = Regex("rate=(\\d+)").find(mimeType)
        return match?.groupValues?.getOrNull(1)?.toIntOrNull()?.coerceIn(8000, 48000)
            ?: DEFAULT_PCM_RATE
    }

    private suspend fun playPcmBytes(key: String, pcmBytes: ByteArray, sampleRate: Int) {
        _state.value = AudioPlaybackState.Playing(key, usedFallback = false)
        try {
            withContext(Dispatchers.IO) {
                val minBuf = AudioTrack.getMinBufferSize(
                    sampleRate,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                )
                val bufferSize = maxOf(minBuf, pcmBytes.size)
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
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .setBufferSizeInBytes(bufferSize)
                    .build()

                audioTrack = track
                track.write(pcmBytes, 0, pcmBytes.size)
                track.play()

                val durationMs = ((pcmBytes.size / 2.0) / sampleRate * 1000.0).toLong().coerceAtLeast(250L)
                kotlinx.coroutines.delay(durationMs + 120L)
                runCatching {
                    track.stop()
                    track.release()
                }
                if (audioTrack === track) {
                    audioTrack = null
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "PCM AudioTrack playback failed, falling back", e)
            playFallbackDeviceTts(key, key.substringAfter('|'))
            return
        }
        if (_state.value is AudioPlaybackState.Playing) {
            _state.value = AudioPlaybackState.Idle
        }
    }

    private suspend fun playEncodedAudioBytes(key: String, bytes: ByteArray, mimeType: String) {
        val ext = when {
            mimeType.contains("wav") -> "wav"
            mimeType.contains("ogg") -> "ogg"
            else -> "mp3"
        }
        val tempFile = withContext(Dispatchers.IO) {
            File.createTempFile("kotoba_tts_", ".$ext", appContext.cacheDir).apply {
                writeBytes(bytes)
            }
        }
        _state.value = AudioPlaybackState.Playing(key, usedFallback = false)
        try {
            val player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                setDataSource(tempFile.absolutePath)
                setOnCompletionListener { mp ->
                    runCatching { mp.release() }
                    if (mediaPlayer === mp) mediaPlayer = null
                    tempFile.delete()
                    scope.launch {
                        if (_state.value is AudioPlaybackState.Playing) {
                            _state.value = AudioPlaybackState.Idle
                        }
                    }
                }
                setOnErrorListener { mp, _, _ ->
                    runCatching { mp.release() }
                    if (mediaPlayer === mp) mediaPlayer = null
                    tempFile.delete()
                    scope.launch {
                        playFallbackDeviceTts(key, key.substringAfter('|'))
                    }
                    true
                }
                prepare()
                start()
            }
            mediaPlayer = player
        } catch (e: Exception) {
            Log.w(TAG, "MediaPlayer playback failed, falling back", e)
            tempFile.delete()
            playFallbackDeviceTts(key, key.substringAfter('|'))
        }
    }

    private fun playFallbackDeviceTts(key: String, textToSpeak: String) {
        val tts = androidTts
        if (tts != null && isAndroidTtsReady) {
            _state.value = AudioPlaybackState.Playing(key, usedFallback = true)
            val result = tts.speak(textToSpeak, TextToSpeech.QUEUE_FLUSH, null, key)
            if (result == TextToSpeech.ERROR) {
                _state.value = AudioPlaybackState.Idle
            }
        } else {
            _state.value = AudioPlaybackState.Idle
        }
    }

    fun stop() {
        currentJob?.cancel()
        stopActivePlayback()
        _state.value = AudioPlaybackState.Idle
    }

    private fun stopActivePlayback() {
        runCatching {
            mediaPlayer?.stop()
            mediaPlayer?.release()
        }
        mediaPlayer = null

        runCatching {
            audioTrack?.stop()
            audioTrack?.release()
        }
        audioTrack = null

        runCatching {
            androidTts?.stop()
        }
    }

    fun release() {
        stop()
        runCatching { androidTts?.shutdown() }
        androidTts = null
        scope.cancel()
    }
}
