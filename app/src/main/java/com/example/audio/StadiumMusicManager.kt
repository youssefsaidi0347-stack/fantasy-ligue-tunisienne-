package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

enum class MusicPlaybackState {
    MISSING_FILE,
    DISABLED,
    READY_NEEDS_TAP,
    PREPARING,
    PLAYING,
    PAUSED,
    ERROR,
}

/**
 * Gestionnaire singleton de la musique « Football Soccer Stadium – Tunetank ».
 * - Utilise exclusivement res/raw/football_soccer_stadium.mp3 s'il est présent dans le projet,
 *   ou le fichier MP3 importé par l'utilisateur via Paramètres (aucune musique de remplacement,
 *   aucune lecture simulée).
 * - Reste actif pendant toute la navigation entre les pages sans relancer la piste.
 * - Gère le focus audio Android : si la lecture automatique est bloquée ou refusée par le système,
 *   l'état passe à READY_NEEDS_TAP afin d'afficher le bouton « Activer la musique ».
 * - Transition douce (fade-in / fade-out) avec prise en compte immédiate du curseur de volume.
 */
object StadiumMusicManager {
    const val TRACK_DISPLAY_NAME = "Football Soccer Stadium – Tunetank"
    private const val BUNDLED_RAW_NAME = "football_soccer_stadium"
    private const val IMPORTED_FILE_NAME = "football_soccer_stadium.mp3"
    private const val FADE_STEPS = 20
    private const val FADE_DURATION_MS = 900L

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var appContext: Context? = null
    private var mediaPlayer: MediaPlayer? = null
    private var audioManager: AudioManager? = null
    private var audioFocusRequest: AudioFocusRequest? = null
    private var fadeJob: Job? = null
    private var currentSourceKey: String? = null
    private var currentTargetVolume: Float = 0.65f
    private var isPrepared: Boolean = false
    private var isPreparing: Boolean = false
    private var isFadingOutToStop: Boolean = false
    private var lastSettings: AudioSettings = AudioSettings()

    private val _playbackState = MutableStateFlow(MusicPlaybackState.MISSING_FILE)
    val playbackState: StateFlow<MusicPlaybackState> = _playbackState.asStateFlow()

    private val audioFocusChangeListener = AudioManager.OnAudioFocusChangeListener { focusChange ->
        when (focusChange) {
            AudioManager.AUDIOFOCUS_LOSS -> {
                pauseWithFade()
                if (lastSettings.musicEnabled && hasCurrentFileAvailable()) {
                    _playbackState.value = MusicPlaybackState.READY_NEEDS_TAP
                }
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                pauseWithFade()
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                mediaPlayer?.let { mp ->
                    if (isPrepared && mp.isPlaying) {
                        val duckVol = currentTargetVolume * 0.25f
                        runCatching { mp.setVolume(duckVol, duckVol) }
                    }
                }
            }
            AudioManager.AUDIOFOCUS_GAIN -> {
                val ctx = appContext
                if (ctx != null && lastSettings.musicEnabled && hasCurrentFileAvailable()) {
                    startOrResume(ctx, lastSettings, fromUserGesture = false)
                }
            }
        }
    }

    fun hasBundledTrack(context: Context): Boolean = getBundledRawId(context.applicationContext) != 0

    fun hasAudioAvailable(context: Context, settings: AudioSettings): Boolean {
        val ctx = context.applicationContext
        if (hasBundledTrack(ctx)) return true
        val path = settings.importedFilePath ?: return false
        return File(path).let { it.exists() && it.length() > 0L }
    }

    fun resolveSourceLabel(context: Context, settings: AudioSettings): String? {
        val ctx = context.applicationContext
        return when {
            hasBundledTrack(ctx) -> "$TRACK_DISPLAY_NAME (inclus)"
            settings.importedFilePath != null && File(settings.importedFilePath).let { it.exists() && it.length() > 0L } ->
                settings.importedFileName ?: "$TRACK_DISPLAY_NAME (importé)"
            else -> null
        }
    }

    fun syncStatus(context: Context, settings: AudioSettings) {
        val ctx = context.applicationContext
        appContext = ctx
        lastSettings = settings
        when {
            !hasAudioAvailable(ctx, settings) -> _playbackState.value = MusicPlaybackState.MISSING_FILE
            !settings.musicEnabled -> _playbackState.value = MusicPlaybackState.DISABLED
            mediaPlayer?.isPlaying == true && !isFadingOutToStop -> _playbackState.value = MusicPlaybackState.PLAYING
            isPreparing -> _playbackState.value = MusicPlaybackState.PREPARING
            _playbackState.value == MusicPlaybackState.MISSING_FILE || _playbackState.value == MusicPlaybackState.DISABLED ->
                _playbackState.value = MusicPlaybackState.READY_NEEDS_TAP
        }
    }

    suspend fun importMp3FromUri(context: Context, uri: Uri): Result<Pair<String, String>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val ctx = context.applicationContext
                val displayName = resolveDisplayName(ctx, uri) ?: IMPORTED_FILE_NAME
                val tempFile = File(ctx.filesDir, "$IMPORTED_FILE_NAME.tmp")
                val outFile = File(ctx.filesDir, IMPORTED_FILE_NAME)

                ctx.contentResolver.openInputStream(uri)?.use { input ->
                    tempFile.outputStream().use { output ->
                        input.copyTo(output)
                    }
                } ?: error("Impossible de lire le fichier sélectionné.")

                if (tempFile.length() == 0L) {
                    tempFile.delete()
                    error("Le fichier sélectionné est vide.")
                }

                // Vérifie que le fichier est réellement une piste audio décodable
                val isValidAudio = validateAudioFile(tempFile)
                if (!isValidAudio) {
                    tempFile.delete()
                    error("Le fichier sélectionné n'est pas un fichier audio MP3 valide.")
                }

                if (outFile.exists()) {
                    outFile.delete()
                }
                if (!tempFile.renameTo(outFile)) {
                    tempFile.copyTo(outFile, overwrite = true)
                    tempFile.delete()
                }
                outFile.absolutePath to displayName
            }
        }

    fun applySettings(context: Context, settings: AudioSettings) {
        val ctx = context.applicationContext
        appContext = ctx
        lastSettings = settings
        currentTargetVolume = settings.volumePercent.coerceIn(0, 100) / 100f

        if (!hasAudioAvailable(ctx, settings)) {
            releaseInternal(keepStatus = true)
            _playbackState.value = MusicPlaybackState.MISSING_FILE
            return
        }
        if (!settings.musicEnabled) {
            pauseWithFade(markDisabled = true)
            return
        }
        startOrResume(ctx, settings, fromUserGesture = false)
    }

    fun activateByUserClick(context: Context, settings: AudioSettings) {
        val ctx = context.applicationContext
        appContext = ctx
        lastSettings = settings.copy(musicEnabled = true)
        currentTargetVolume = settings.volumePercent.coerceIn(0, 100) / 100f
        if (!hasAudioAvailable(ctx, lastSettings)) {
            _playbackState.value = MusicPlaybackState.MISSING_FILE
            return
        }
        startOrResume(ctx, lastSettings, fromUserGesture = true)
    }

    fun setVolume(volumePercent: Int) {
        currentTargetVolume = volumePercent.coerceIn(0, 100) / 100f
        lastSettings = lastSettings.copy(volumePercent = volumePercent.coerceIn(0, 100))
        val player = mediaPlayer ?: return
        if (isPrepared && !isFadingOutToStop) {
            // Stoppe un éventuel fade-in en cours pour appliquer immédiatement le réglage utilisateur
            if (fadeJob?.isActive == true) {
                fadeJob?.cancel()
                fadeJob = null
            }
            if (runCatching { player.isPlaying }.getOrDefault(false)) {
                runCatching { player.setVolume(currentTargetVolume, currentTargetVolume) }
            }
        }
    }

    fun startOrResume(
        context: Context,
        settings: AudioSettings,
        fromUserGesture: Boolean = false,
    ) {
        val ctx = context.applicationContext
        appContext = ctx
        lastSettings = settings
        currentTargetVolume = settings.volumePercent.coerceIn(0, 100) / 100f

        val rawId = getBundledRawId(ctx)
        val importedPath = settings.importedFilePath?.takeIf { File(it).let { f -> f.exists() && f.length() > 0L } }

        val desiredKey = when {
            rawId != 0 -> "raw:$rawId"
            importedPath != null -> "file:$importedPath"
            else -> {
                _playbackState.value = MusicPlaybackState.MISSING_FILE
                return
            }
        }

        if (!settings.musicEnabled && !fromUserGesture) {
            _playbackState.value = MusicPlaybackState.DISABLED
            return
        }

        // Ne relance jamais la musique si la même piste est déjà en cours de chargement ou de lecture
        if (mediaPlayer != null && currentSourceKey == desiredKey) {
            if (isPreparing) {
                isFadingOutToStop = false
                _playbackState.value = MusicPlaybackState.PREPARING
                return
            }
            if (isPrepared) {
                isFadingOutToStop = false
                val playingNow = runCatching { mediaPlayer?.isPlaying == true }.getOrDefault(false)
                if (playingNow) {
                    if (fadeJob?.isActive != true) {
                        runCatching { mediaPlayer?.setVolume(currentTargetVolume, currentTargetVolume) }
                    }
                    _playbackState.value = MusicPlaybackState.PLAYING
                } else {
                    if (!requestAudioFocus(ctx)) {
                        _playbackState.value = MusicPlaybackState.READY_NEEDS_TAP
                        return
                    }
                    fadeIn(mediaPlayer!!)
                }
                return
            }
        }

        if (!requestAudioFocus(ctx)) {
            _playbackState.value = MusicPlaybackState.READY_NEEDS_TAP
            return
        }

        releaseInternal(keepStatus = true)
        currentSourceKey = desiredKey

        val player = try {
            if (rawId != 0) {
                MediaPlayer().apply {
                    setAudioAttributes(buildAudioAttributes())
                    val afd = ctx.resources.openRawResourceFd(rawId)
                    setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                    afd.close()
                }
            } else {
                MediaPlayer().apply {
                    setAudioAttributes(buildAudioAttributes())
                    setDataSource(importedPath!!)
                }
            }
        } catch (_: Exception) {
            currentSourceKey = null
            _playbackState.value = MusicPlaybackState.ERROR
            return
        }

        mediaPlayer = player
        isPrepared = false
        isPreparing = true
        isFadingOutToStop = false
        _playbackState.value = MusicPlaybackState.PREPARING

        player.isLooping = true
        runCatching { player.setVolume(0f, 0f) }

        player.setOnPreparedListener { mp ->
            if (mediaPlayer !== mp) return@setOnPreparedListener
            isPreparing = false
            isPrepared = true
            if (isFadingOutToStop || !lastSettings.musicEnabled) {
                _playbackState.value = if (lastSettings.musicEnabled) {
                    MusicPlaybackState.PAUSED
                } else {
                    MusicPlaybackState.DISABLED
                }
                return@setOnPreparedListener
            }
            fadeIn(mp)
        }

        player.setOnErrorListener { mp, _, _ ->
            if (mediaPlayer === mp) {
                releaseInternal(keepStatus = true)
                _playbackState.value = MusicPlaybackState.ERROR
            }
            true
        }

        try {
            player.prepareAsync()
        } catch (_: Exception) {
            releaseInternal(keepStatus = true)
            _playbackState.value = MusicPlaybackState.ERROR
        }
    }

    fun pauseWithFade(markDisabled: Boolean = false) {
        val player = mediaPlayer
        if (player == null) {
            if (markDisabled && hasCurrentFileAvailable()) {
                _playbackState.value = MusicPlaybackState.DISABLED
            }
            return
        }
        val playingNow = runCatching { player.isPlaying }.getOrDefault(false)
        if (!isPrepared || !playingNow) {
            isFadingOutToStop = true
            abandonAudioFocus()
            _playbackState.value = when {
                !hasCurrentFileAvailable() -> MusicPlaybackState.MISSING_FILE
                markDisabled -> MusicPlaybackState.DISABLED
                else -> MusicPlaybackState.PAUSED
            }
            return
        }

        isFadingOutToStop = true
        fadeJob?.cancel()
        fadeJob = scope.launch {
            val startVol = currentTargetVolume
            val stepDelay = FADE_DURATION_MS / FADE_STEPS
            for (step in FADE_STEPS downTo 0) {
                val vol = startVol * (step.toFloat() / FADE_STEPS)
                runCatching { player.setVolume(vol, vol) }
                delay(stepDelay)
            }
            runCatching {
                if (player.isPlaying) player.pause()
            }
            abandonAudioFocus()
            _playbackState.value = when {
                !hasCurrentFileAvailable() -> MusicPlaybackState.MISSING_FILE
                markDisabled -> MusicPlaybackState.DISABLED
                else -> MusicPlaybackState.PAUSED
            }
        }
    }

    fun release() {
        releaseInternal(keepStatus = true)
        abandonAudioFocus()
    }

    private fun fadeIn(player: MediaPlayer) {
        fadeJob?.cancel()
        fadeJob = scope.launch {
            val started = runCatching {
                player.setVolume(0f, 0f)
                if (!player.isPlaying) player.start()
                player.isPlaying
            }.getOrDefault(false)

            if (!started) {
                _playbackState.value = MusicPlaybackState.READY_NEEDS_TAP
                return@launch
            }

            _playbackState.value = MusicPlaybackState.PLAYING
            val stepDelay = FADE_DURATION_MS / FADE_STEPS
            for (step in 1..FADE_STEPS) {
                if (isFadingOutToStop) return@launch
                val vol = currentTargetVolume * (step.toFloat() / FADE_STEPS)
                runCatching { player.setVolume(vol, vol) }
                delay(stepDelay)
            }
            if (!isFadingOutToStop) {
                runCatching { player.setVolume(currentTargetVolume, currentTargetVolume) }
            }
        }
    }

    private fun releaseInternal(keepStatus: Boolean) {
        fadeJob?.cancel()
        fadeJob = null
        isPrepared = false
        isPreparing = false
        isFadingOutToStop = false
        currentSourceKey = null
        mediaPlayer?.let { mp ->
            runCatching {
                if (mp.isPlaying) mp.stop()
            }
            runCatching { mp.release() }
        }
        mediaPlayer = null
        if (!keepStatus) {
            _playbackState.value = MusicPlaybackState.MISSING_FILE
        }
    }

    private fun hasCurrentFileAvailable(): Boolean {
        val ctx = appContext ?: return false
        return hasAudioAvailable(ctx, lastSettings)
    }

    private fun requestAudioFocus(context: Context): Boolean {
        val manager = audioManager ?: (context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager).also {
            audioManager = it
        } ?: return true

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val req = audioFocusRequest ?: AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(buildAudioAttributes())
                .setAcceptsDelayedFocusGain(false)
                .setOnAudioFocusChangeListener(audioFocusChangeListener)
                .build()
                .also { audioFocusRequest = it }
            manager.requestAudioFocus(req) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        } else {
            @Suppress("DEPRECATION")
            manager.requestAudioFocus(
                audioFocusChangeListener,
                AudioManager.STREAM_MUSIC,
                AudioManager.AUDIOFOCUS_GAIN,
            ) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        }
    }

    private fun abandonAudioFocus() {
        val manager = audioManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            audioFocusRequest?.let { manager.abandonAudioFocusRequest(it) }
        } else {
            @Suppress("DEPRECATION")
            manager.abandonAudioFocus(audioFocusChangeListener)
        }
    }

    private fun validateAudioFile(file: File): Boolean {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.absolutePath)
            val hasAudio = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO)
            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            (hasAudio == "yes" || durationMs > 0L)
        } catch (_: Exception) {
            false
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun getBundledRawId(context: Context): Int =
        context.resources.getIdentifier(BUNDLED_RAW_NAME, "raw", context.packageName)

    private fun buildAudioAttributes(): AudioAttributes =
        AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()

    private fun resolveDisplayName(context: Context, uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        }.getOrNull()
    }
}
