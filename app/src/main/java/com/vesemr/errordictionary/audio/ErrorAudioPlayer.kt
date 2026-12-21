package com.vesemr.errordictionary.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import java.util.Locale

enum class AudioSource(val label: String) {
    RECORDING("Kendi Sesin"),
    TTS("Cihaz Sesi")
}

sealed interface PlaybackState {
    object Idle : PlaybackState
    data class Loading(val errorId: String, val source: AudioSource) : PlaybackState
    data class Playing(
        val errorId: String,
        val source: AudioSource,
        val positionMs: Int,
        val durationMs: Int
    ) : PlaybackState
    data class Paused(
        val errorId: String,
        val source: AudioSource,
        val positionMs: Int,
        val durationMs: Int
    ) : PlaybackState
    data class Error(val errorId: String, val message: String) : PlaybackState
}

class ErrorAudioPlayer(
    context: Context,
    private val onStateChanged: (PlaybackState) -> Unit
) {
    private data class PendingTts(
        val errorId: String,
        val text: String,
        val locale: Locale
    )

    companion object {
        private const val TAG = "ErrorAudio"
    }

    private val appContext = context.applicationContext
    private val handler = Handler(Looper.getMainLooper())
    private val supportedExtensions = listOf("m4a", "mp3")

    private val audioFiles: Set<String> by lazy {
        val list = appContext.assets.list("audio")
            ?.map { it.lowercase(Locale.ROOT) }
            ?.toSet()
            .orEmpty()
        Log.d(TAG, "assets/audio içinde bulunan dosyalar (${list.size}): $list")
        list
    }

    private val speechAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build()

    private var mediaPlayer: MediaPlayer? = null
    private var tts: TextToSpeech? = null
    private var isTtsReady = false
    private var pendingTts: PendingTts? = null
    private var isReleased = false

    private var currentErrorId: String? = null
    private var currentSource: AudioSource? = null
    private var currentUtteranceId: String? = null
    private var isPreparing = false
    private var isPaused = false
    private var currentSpeed = 1.0f

    private val progressRunnable = object : Runnable {
        override fun run() {
            val mp = mediaPlayer
            val id = currentErrorId
            if (mp != null && id != null && currentSource == AudioSource.RECORDING && !isPreparing && !isPaused) {
                runCatching {
                    notifyState(
                        PlaybackState.Playing(
                            errorId = id,
                            source = AudioSource.RECORDING,
                            positionMs = mp.currentPosition,
                            durationMs = mp.duration.coerceAtLeast(0)
                        )
                    )
                }
                handler.postDelayed(this, 200L)
            }
        }
    }

    init {
        tts = TextToSpeech(appContext) { status ->
            handler.post {
                if (isReleased) return@post
                isTtsReady = (status == TextToSpeech.SUCCESS)
                Log.d(TAG, "TTS hazır mı: $isTtsReady (status=$status)")
                if (isTtsReady) {
                    tts?.setAudioAttributes(speechAttributes)
                    configureTtsListener()
                    val pending = pendingTts
                    pendingTts = null
                    if (pending != null) {
                        startTts(pending.errorId, pending.text, pending.locale)
                    }
                } else {
                    val pending = pendingTts
                    pendingTts = null
                    if (pending != null) {
                        notifyState(
                            PlaybackState.Error(
                                pending.errorId,
                                "Cihaz ses motoru başlatılamadı"
                            )
                        )
                    }
                }
            }
        }
    }

    private fun configureTtsListener() {
        tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                handler.post {
                    if (utteranceId != currentUtteranceId) return@post
                    val id = currentErrorId ?: return@post
                    notifyState(PlaybackState.Playing(id, AudioSource.TTS, 0, 0))
                }
            }

            override fun onDone(utteranceId: String?) {
                handler.post {
                    if (utteranceId != currentUtteranceId) return@post
                    stop()
                }
            }

            override fun onStop(utteranceId: String?, interrupted: Boolean) {
                handler.post {
                    if (utteranceId != currentUtteranceId) return@post
                    stop()
                }
            }

            @Deprecated("API 21 öncesi için gerekli abstract override")
            override fun onError(utteranceId: String?) {
                handleTtsError(utteranceId, -1)
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                handleTtsError(utteranceId, errorCode)
            }
        })
    }

    private fun handleTtsError(utteranceId: String?, errorCode: Int) {
        handler.post {
            if (utteranceId != currentUtteranceId) return@post
            Log.e(TAG, "TTS okuma hatası: code=$errorCode, utterance=$utteranceId")
            val id = currentErrorId.orEmpty()
            stopInternal()
            notifyState(PlaybackState.Error(id, "Cihaz sesi okunurken hata oluştu"))
        }
    }

    private fun notifyState(state: PlaybackState) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            onStateChanged(state)
        } else {
            handler.post { onStateChanged(state) }
        }
    }

    private val explicitMapping = mapOf(
        "arrayindexoutofboundsexception / indexoutofrangeexception" to "index_out_of_bounds_exception.m4a",
        "classcastexception / invalidcastexception" to "class_cast_exception.m4a",
        "arithmeticexception: / by zero" to "arithmetic_exception.m4a",
        "foreign key constraint fails (error 1452 / 1005)" to "foreign_key_constraint_error.m4a",
        "cors policy: no 'access-control-allow-origin'" to "cors_error.m4a",
        "cannot find symbol / unresolved reference" to "cannot_find_symbol_error.m4a",
        "activitynotfoundexception" to "activity_not_found_exception.m4a",
        "anr (application not responding)" to "application_not_responding_anr.m4a",
        "conflict (content): merge conflict in file" to "git_merge_conflict.m4a",
        "calledfromwrongthreadexception" to "called_from_wrong_thread_exception.m4a"
    )

    fun sanitizeId(rawId: String): String {
        return rawId.trim()
            .lowercase(Locale.ROOT)
            .replace(Regex("[^a-z0-9_-]"), "_")
    }

    fun findAssetPath(errorId: String): String? {
        val normalizedId = errorId.trim().lowercase(Locale.ROOT)
        val mappedFileName = explicitMapping[normalizedId]
        if (mappedFileName != null && mappedFileName in audioFiles) {
            Log.d(TAG, "Explicit mapping matched: ID='$errorId' -> file='$mappedFileName'")
            return "audio/$mappedFileName"
        }

        val baseName = sanitizeId(errorId)
        val matchedFile = supportedExtensions
            .map { "$baseName.$it" }
            .firstOrNull { it in audioFiles }
        Log.d(TAG, "Aranan ID='$errorId' -> base='$baseName' -> eşleşen=${matchedFile ?: "YOK (TTS kullanılacak)"}")
        return matchedFile?.let { "audio/$it" }
    }

    fun hasRecording(errorId: String): Boolean = findAssetPath(errorId) != null

    fun playOrToggle(
        errorId: String,
        fallbackText: String,
        locale: Locale = Locale.US
    ) {
        val assetPath = findAssetPath(errorId)

        // 1. Kendi kaydın varsa MediaPlayer ile oynat
        if (assetPath != null) {
            if (currentErrorId == errorId && currentSource == AudioSource.RECORDING && mediaPlayer != null) {
                if (isPreparing) return
                if (isPaused) resumeRecording() else pause()
                return
            }
            startRecording(errorId, assetPath)
            return
        }

        // 2. Kendi kaydın yoksa cihaz TTS motorunu kullan
        if (currentErrorId == errorId && currentSource == AudioSource.TTS) {
            stop()
            return
        }

        if (fallbackText.isBlank()) {
            notifyState(PlaybackState.Error(errorId, "Okunacak metin bulunamadı"))
            return
        }

        startTts(errorId, fallbackText, locale)
    }

    private fun startRecording(errorId: String, assetPath: String) {
        stopInternal()
        isPreparing = true
        isPaused = false
        currentErrorId = errorId
        currentSource = AudioSource.RECORDING
        notifyState(PlaybackState.Loading(errorId, AudioSource.RECORDING))

        val mp = MediaPlayer()
        mediaPlayer = mp

        try {
            mp.setAudioAttributes(speechAttributes)
            appContext.assets.openFd(assetPath).use { afd ->
                mp.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
            }

            mp.setOnPreparedListener { prepared ->
                if (mediaPlayer !== prepared) return@setOnPreparedListener
                isPreparing = false
                isPaused = false
                prepared.start()
                applyRecordingSpeed(prepared)
                handler.post(progressRunnable)
            }

            mp.setOnCompletionListener { completed ->
                if (mediaPlayer !== completed) return@setOnCompletionListener
                stop()
            }

            mp.setOnErrorListener { failed, what, extra ->
                if (mediaPlayer !== failed) return@setOnErrorListener true
                Log.e(TAG, "MediaPlayer hatası: what=$what, extra=$extra, asset=$assetPath")
                stopInternal()
                notifyState(PlaybackState.Error(errorId, "Kayıt oynatma hatası ($what/$extra)"))
                true
            }

            mp.prepareAsync()
        } catch (e: Exception) {
            Log.e(TAG, "Ses açılamadı: $assetPath", e)
            stopInternal()
            notifyState(PlaybackState.Error(errorId, "Ses açılamadı: ${e.localizedMessage}"))
        }
    }

    private fun startTts(errorId: String, text: String, locale: Locale) {
        stopInternal()
        currentErrorId = errorId
        currentSource = AudioSource.TTS
        notifyState(PlaybackState.Loading(errorId, AudioSource.TTS))

        val engine = tts ?: run {
            stopInternal()
            notifyState(PlaybackState.Error(errorId, "Ses motoru kullanılamıyor"))
            return
        }

        if (!isTtsReady) {
            // İlk açılışta TTS henüz hazır değilse beklet, hazır olunca otomatik okusun
            pendingTts = PendingTts(errorId, text, locale)
            return
        }

        var langResult = engine.setLanguage(locale)
        if (langResult == TextToSpeech.LANG_MISSING_DATA || langResult == TextToSpeech.LANG_NOT_SUPPORTED) {
            if (locale != Locale.ENGLISH) {
                langResult = engine.setLanguage(Locale.ENGLISH)
            }
        }
        if (langResult == TextToSpeech.LANG_MISSING_DATA || langResult == TextToSpeech.LANG_NOT_SUPPORTED) {
            stopInternal()
            notifyState(
                PlaybackState.Error(
                    errorId,
                    "Cihazda ${locale.displayLanguage} ses paketi yüklü değil"
                )
            )
            return
        }

        engine.setSpeechRate(currentSpeed)
        val utteranceId = "${sanitizeId(errorId)}_${System.nanoTime()}"
        currentUtteranceId = utteranceId

        val result = engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
        if (result == TextToSpeech.ERROR) {
            stopInternal()
            notifyState(PlaybackState.Error(errorId, "Cihaz sesi başlatılamadı"))
        }
    }

    fun pause() {
        if (currentSource == AudioSource.TTS) {
            stop()
            return
        }

        val mp = mediaPlayer ?: return
        val id = currentErrorId ?: return
        if (isPreparing || !mp.isPlaying) return

        handler.removeCallbacks(progressRunnable)
        mp.pause()
        isPaused = true
        notifyState(
            PlaybackState.Paused(
                errorId = id,
                source = AudioSource.RECORDING,
                positionMs = mp.currentPosition,
                durationMs = mp.duration.coerceAtLeast(0)
            )
        )
    }

    private fun resumeRecording() {
        val mp = mediaPlayer ?: return
        if (isPreparing) return
        mp.start()
        isPaused = false
        applyRecordingSpeed(mp)
        handler.post(progressRunnable)
    }

    fun seekTo(positionMs: Int) {
        if (currentSource != AudioSource.RECORDING) return
        val mp = mediaPlayer ?: return
        if (isPreparing) return
        mp.seekTo(positionMs.coerceIn(0, mp.duration.coerceAtLeast(0)))
    }

    fun setSpeed(speed: Float) {
        currentSpeed = speed.coerceIn(0.5f, 2.0f)
        if (currentSource == AudioSource.RECORDING) {
            val mp = mediaPlayer ?: return
            if (!isPreparing && !isPaused && mp.isPlaying) {
                applyRecordingSpeed(mp)
            }
        } else {
            // Not: TTS yeni hızı bir sonraki okumada (yeniden başlatınca) uygular
            tts?.setSpeechRate(currentSpeed)
        }
    }

    private fun applyRecordingSpeed(mp: MediaPlayer) {
        runCatching {
            if (mp.playbackParams.speed != currentSpeed) {
                mp.playbackParams = mp.playbackParams.setSpeed(currentSpeed)
            }
        }
    }

    fun stop() {
        stopInternal()
        notifyState(PlaybackState.Idle)
    }

    private fun stopInternal() {
        handler.removeCallbacks(progressRunnable)
        pendingTts = null
        currentUtteranceId = null

        val mp = mediaPlayer
        mediaPlayer = null
        if (mp != null) {
            runCatching { if (mp.isPlaying) mp.stop() }
            runCatching { mp.reset() }
            runCatching { mp.release() }
        }

        runCatching { tts?.stop() }

        currentErrorId = null
        currentSource = null
        isPreparing = false
        isPaused = false
    }

    fun release() {
        isReleased = true
        stopInternal()
        runCatching { tts?.shutdown() }
        tts = null
    }
}