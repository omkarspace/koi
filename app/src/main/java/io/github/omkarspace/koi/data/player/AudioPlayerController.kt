package io.github.omkarspace.koi.data.player

import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import io.github.omkarspace.koi.data.local.DownloadedMediaDao
import io.github.omkarspace.koi.data.local.DownloadedMediaEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AudioMiniPlayerState(
    val activeItem: DownloadedMediaEntity? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val playbackSpeed: Float = 1f,
    val sleepTimerRemainingSec: Int = 0,
    val errorMessage: String? = null
)

/**
 * Podcast-grade in-app offline audio/lecture player backing the Docked Mini-Player:
 * - Persists & resumes exact playback position per item in Room DB
 * - -15s / +15s skip controls & variable playback speed (0.75x - 2x)
 * - Built-in sleep timer (OFF / 15m / 30m / 60m) with live countdown
 */
class AudioPlayerController(
    private val context: Context,
    private val downloadedMediaDao: DownloadedMediaDao? = null,
    private val persistenceScope: CoroutineScope? = null
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var exoPlayer: ExoPlayer? = null
    private var sleepRemainingMs: Long = 0L
    private var lastTickMs: Long = 0L
    private var lastSavedPosAtMs: Long = 0L

    private val _state = MutableStateFlow(AudioMiniPlayerState())
    val state: StateFlow<AudioMiniPlayerState> = _state.asStateFlow()

    private fun persistCurrentPosition(forceResetZero: Boolean = false) {
        val item = _state.value.activeItem ?: return
        if (item.id <= 0L) return
        val dao = downloadedMediaDao ?: return
        val scope = persistenceScope ?: return
        val pos = if (forceResetZero) 0L else (exoPlayer?.currentPosition ?: _state.value.positionMs).coerceAtLeast(0L)
        lastSavedPosAtMs = System.currentTimeMillis()
        scope.launch(Dispatchers.IO) {
            runCatching { dao.setLastPositionMs(item.id, pos) }
        }
    }

    private val progressPoller = object : Runnable {
        override fun run() {
            val player = exoPlayer ?: return
            val now = System.currentTimeMillis()
            val dtMs = if (lastTickMs > 0L) (now - lastTickMs).coerceIn(0L, 2_000L) else 0L
            lastTickMs = now
            val pos = player.currentPosition.coerceAtLeast(0L)
            val dur = player.duration.coerceAtLeast(_state.value.durationMs)

            var sleepRemSec = 0
            if (sleepRemainingMs > 0L) {
                if (player.isPlaying) {
                    sleepRemainingMs = (sleepRemainingMs - dtMs).coerceAtLeast(0L)
                }
                if (sleepRemainingMs <= 0L) {
                    player.pause()
                    persistCurrentPosition()
                } else {
                    sleepRemSec = ((sleepRemainingMs + 999L) / 1000L).toInt()
                }
            }

            if (player.isPlaying && now - lastSavedPosAtMs >= 5_000L) {
                persistCurrentPosition()
            }

            _state.update {
                it.copy(
                    positionMs = pos,
                    durationMs = dur,
                    isPlaying = player.isPlaying,
                    sleepTimerRemainingSec = sleepRemSec
                )
            }
            if (player.isPlaying) {
                mainHandler.postDelayed(this, 350L)
            }
        }
    }

    private fun ensurePlayer(): ExoPlayer {
        return exoPlayer ?: ExoPlayer.Builder(context.applicationContext)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                /* handleAudioFocus = */ true
            )
            .setHandleAudioBecomingNoisy(true)
            .build()
            .also { player ->
                player.addListener(object : Player.Listener {
                    override fun onIsPlayingChanged(isPlaying: Boolean) {
                        _state.update { it.copy(isPlaying = isPlaying) }
                        mainHandler.removeCallbacks(progressPoller)
                        if (isPlaying) {
                            lastTickMs = System.currentTimeMillis()
                            mainHandler.post(progressPoller)
                        } else {
                            lastTickMs = 0L
                            persistCurrentPosition()
                        }
                    }

                    override fun onPlaybackStateChanged(playbackState: Int) {
                        if (playbackState == Player.STATE_READY) {
                            _state.update { it.copy(durationMs = player.duration.coerceAtLeast(0L)) }
                        } else if (playbackState == Player.STATE_ENDED) {
                            persistCurrentPosition(forceResetZero = true)
                            _state.update { it.copy(isPlaying = false, positionMs = it.durationMs) }
                        }
                    }

                    override fun onPlayerError(error: PlaybackException) {
                        android.util.Log.w("AudioPlayerController", "Playback error: ${error.errorCodeName}", error)
                        mainHandler.removeCallbacks(progressPoller)
                        lastTickMs = 0L
                        persistCurrentPosition()
                        _state.update {
                            it.copy(
                                isPlaying = false,
                                errorMessage = error.localizedMessage ?: "Audio playback failed"
                            )
                        }
                    }
                })
                exoPlayer = player
            }
    }

    fun playItem(item: DownloadedMediaEntity, startPositionMs: Long? = null) {
        if (item.mediaStoreUri.isBlank()) return
        mainHandler.post {
            // Persist outgoing track position before switching
            persistCurrentPosition()
            val player = ensurePlayer()
            val totalMs = (item.durationSec * 1000L).coerceAtLeast(0L)
            val resumeMs = when {
                startPositionMs != null -> startPositionMs.coerceAtLeast(0L)
                item.lastPositionMs > 3_000L && (totalMs == 0L || item.lastPositionMs < totalMs - 5_000L) -> item.lastPositionMs
                else -> 0L
            }
            player.setMediaItem(MediaItem.fromUri(Uri.parse(item.mediaStoreUri)))
            player.setPlaybackSpeed(_state.value.playbackSpeed)
            player.prepare()
            if (resumeMs > 0L) {
                player.seekTo(resumeMs)
            }
            player.playWhenReady = true
            _state.update {
                it.copy(
                    activeItem = item,
                    isPlaying = true,
                    positionMs = resumeMs,
                    durationMs = totalMs,
                    errorMessage = null
                )
            }
            lastTickMs = System.currentTimeMillis()
            mainHandler.removeCallbacks(progressPoller)
            mainHandler.post(progressPoller)
        }
    }

    fun togglePlayPause() {
        mainHandler.post {
            val player = exoPlayer ?: return@post
            if (player.isPlaying) {
                player.pause()
                persistCurrentPosition()
            } else {
                if (player.playbackState == Player.STATE_ENDED) {
                    player.seekTo(0L)
                }
                player.play()
            }
        }
    }

    fun seekBy(deltaMs: Long) {
        mainHandler.post {
            val player = exoPlayer ?: return@post
            val dur = player.duration.coerceAtLeast(_state.value.durationMs)
            val target = (player.currentPosition + deltaMs).let { raw ->
                if (dur > 0L) raw.coerceIn(0L, dur) else raw.coerceAtLeast(0L)
            }
            player.seekTo(target)
            _state.update { it.copy(positionMs = target) }
            persistCurrentPosition()
        }
    }

    fun cycleSpeed() {
        mainHandler.post {
            val next = when (_state.value.playbackSpeed) {
                0.75f -> 1f
                1f -> 1.25f
                1.25f -> 1.5f
                1.5f -> 1.75f
                1.75f -> 2f
                else -> 0.75f
            }
            exoPlayer?.setPlaybackSpeed(next)
            _state.update { it.copy(playbackSpeed = next) }
        }
    }

    fun cycleSleepTimer() {
        mainHandler.post {
            val currentMin = (_state.value.sleepTimerRemainingSec + 59) / 60
            val nextMin = when {
                currentMin <= 0 -> 15
                currentMin <= 15 -> 30
                currentMin <= 30 -> 60
                else -> 0
            }
            sleepRemainingMs = nextMin * 60_000L
            lastTickMs = if (_state.value.isPlaying) System.currentTimeMillis() else 0L
            _state.update { it.copy(sleepTimerRemainingSec = nextMin * 60) }
        }
    }

    fun stopAndDismiss() {
        mainHandler.post {
            persistCurrentPosition()
            sleepRemainingMs = 0L
            lastTickMs = 0L
            mainHandler.removeCallbacks(progressPoller)
            exoPlayer?.stop()
            exoPlayer?.clearMediaItems()
            exoPlayer?.release()
            exoPlayer = null
            _state.value = AudioMiniPlayerState()
        }
    }
}
