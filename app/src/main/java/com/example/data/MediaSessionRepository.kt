package com.example.data

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.SystemClock
import android.provider.Settings
import com.example.model.MusicTrackState
import com.example.service.BuroNotificationListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * CONEXIÓN REAL:
 * Se conecta al servicio nativo MediaSessionManager usando BuroNotificationListener
 * como token para leer carátula real (METADATA_KEY_ALBUM_ART / ART), título, artista,
 * progreso y controles de reproducción del reproductor activo en Android.
 * Si el permiso de Acceso a Notificaciones aún no está concedido o no hay sesión activa,
 * conserva un estado de ejemplo para que la pantalla de Música y la tarjeta mini funcionen.
 */
class MediaSessionRepository(private val context: Context) {

    private val mediaSessionManager =
        context.getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager
    private val listenerComponent = ComponentName(context, BuroNotificationListener::class.java)

    private val _trackState = MutableStateFlow(sampleTrackState(hasAccess = false))
    val trackState: StateFlow<MusicTrackState> = _trackState.asStateFlow()

    private var activeController: MediaController? = null
    private var isListenerRegistered = false

    private val controllerCallback = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) {
            syncFromActiveController()
        }

        override fun onMetadataChanged(metadata: MediaMetadata?) {
            syncFromActiveController()
        }

        override fun onSessionDestroyed() {
            refreshSessions()
        }
    }

    private val activeSessionsListener =
        MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
            bindControllers(controllers.orEmpty())
        }

    fun hasNotificationListenerAccess(): Boolean {
        return runCatching {
            val enabled = Settings.Secure.getString(
                context.contentResolver,
                "enabled_notification_listeners"
            ) ?: return false
            val flat = listenerComponent.flattenToString()
            val shortFlat = listenerComponent.flattenToShortString()
            enabled.contains(flat) || enabled.contains(shortFlat)
        }.getOrDefault(false)
    }

    fun openNotificationAccessSettings() {
        val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
            .onFailure { err ->
                AppDiagnosticLogger.logError("Música", "No se pudo abrir acceso a notificaciones", err)
            }
    }

    fun startObserving() {
        val hasAccess = hasNotificationListenerAccess()
        if (!hasAccess) {
            runCatching { activeController?.unregisterCallback(controllerCallback) }
            activeController = null
            _trackState.value = _trackState.value.copy(hasNotificationAccess = false)
            return
        }
        if (!isListenerRegistered) {
            runCatching {
                mediaSessionManager?.addOnActiveSessionsChangedListener(
                    activeSessionsListener,
                    listenerComponent
                )
                isListenerRegistered = true
            }.onFailure { err ->
                AppDiagnosticLogger.logError("Música", "No se pudo registrar listener multimedia", err)
            }
        }
        refreshSessions()
    }

    fun stopObserving() {
        runCatching { activeController?.unregisterCallback(controllerCallback) }
        activeController = null
        if (isListenerRegistered) {
            runCatching {
                mediaSessionManager?.removeOnActiveSessionsChangedListener(activeSessionsListener)
            }
            isListenerRegistered = false
        }
    }

    fun refreshSessions() {
        val hasAccess = hasNotificationListenerAccess()
        if (!hasAccess) {
            _trackState.value = _trackState.value.copy(hasNotificationAccess = false)
            return
        }
        val controllers = runCatching {
            mediaSessionManager?.getActiveSessions(listenerComponent).orEmpty()
        }.onFailure { err ->
            AppDiagnosticLogger.logError("Música", "Error leyendo sesiones multimedia", err)
        }.getOrElse { emptyList() }
        bindControllers(controllers)
    }

    private fun bindControllers(controllers: List<MediaController>) {
        val chosen = runCatching {
            controllers.firstOrNull {
                it.playbackState?.state == PlaybackState.STATE_PLAYING
            } ?: controllers.firstOrNull()
        }.getOrNull()

        if (chosen?.sessionToken != activeController?.sessionToken) {
            runCatching { activeController?.unregisterCallback(controllerCallback) }
            activeController = chosen
            runCatching { chosen?.registerCallback(controllerCallback) }
                .onFailure { err ->
                    AppDiagnosticLogger.logError("Música", "Error al suscribirse al reproductor", err)
                }
        }
        syncFromActiveController()
    }

    fun syncFromActiveController() {
        val hasAccess = hasNotificationListenerAccess()
        val controller = activeController
        if (controller == null) {
            val current = _trackState.value
            _trackState.value = if (current.isSampleData) {
                current.copy(hasNotificationAccess = hasAccess)
            } else {
                sampleTrackState(hasAccess = hasAccess)
            }
            return
        }

        runCatching {
            val metadata = controller.metadata
            val playback = controller.playbackState
            val title = metadata?.getString(MediaMetadata.METADATA_KEY_TITLE)
                ?: metadata?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
                ?: "Sin título"
            val artist = metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST)
                ?: metadata?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
                ?: "Reproductor del sistema"
            val art = metadata?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
                ?: metadata?.getBitmap(MediaMetadata.METADATA_KEY_ART)
            val duration = metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION)?.coerceAtLeast(1L) ?: 0L
            val isPlaying = playback?.state == PlaybackState.STATE_PLAYING
            val position = computeCurrentPosition(playback, duration)

            _trackState.value = MusicTrackState(
                title = title,
                artist = artist,
                albumArt = art,
                isPlaying = isPlaying,
                positionMs = position,
                durationMs = duration,
                isSampleData = false,
                hasNotificationAccess = hasAccess,
                activePackage = controller.packageName
            )
        }.onFailure { err ->
            AppDiagnosticLogger.logError("Música", "Error leyendo metadatos multimedia", err)
            activeController = null
            _trackState.value = sampleTrackState(hasAccess = hasAccess)
        }
    }

    fun tickPlaybackPosition() {
        val current = _trackState.value
        if (!current.isPlaying) return
        if (!current.isSampleData && activeController != null) {
            val updatedPos = computeCurrentPosition(activeController?.playbackState, current.durationMs)
            _trackState.value = current.copy(positionMs = updatedPos)
        } else if (current.isSampleData) {
            val nextPos = (current.positionMs + 1_000L) % current.durationMs.coerceAtLeast(1_000L)
            _trackState.value = current.copy(positionMs = nextPos)
        }
    }

    fun togglePlayPause() {
        val controller = activeController
        if (controller != null) {
            val playing = controller.playbackState?.state == PlaybackState.STATE_PLAYING
            if (playing) controller.transportControls.pause() else controller.transportControls.play()
        } else {
            val cur = _trackState.value
            _trackState.value = cur.copy(isPlaying = !cur.isPlaying)
        }
    }

    fun pauseIfPlaying() {
        val controller = activeController
        if (controller != null) {
            if (controller.playbackState?.state == PlaybackState.STATE_PLAYING) {
                controller.transportControls.pause()
            }
        } else if (_trackState.value.isPlaying) {
            _trackState.value = _trackState.value.copy(isPlaying = false)
        }
    }

    fun skipToNext() {
        val controller = activeController
        if (controller != null) {
            controller.transportControls.skipToNext()
        } else {
            _trackState.value = _trackState.value.copy(
                title = "Nocturne in E-Flat (Demo)",
                artist = "Ejemplo de sesión",
                positionMs = 0L,
                isPlaying = true
            )
        }
    }

    fun skipToPrevious() {
        val controller = activeController
        if (controller != null) {
            controller.transportControls.skipToPrevious()
        } else {
            _trackState.value = _trackState.value.copy(
                title = "Midnight City (Demo)",
                artist = "M83 — Sesión de ejemplo",
                positionMs = 0L,
                isPlaying = true
            )
        }
    }

    /**
     * Abre la aplicación dueña de la sesión multimedia activa (ej. YouTube Music, Spotify)
     * usando su paquete real, sin asumir cuál es ni crashear si no se puede abrir.
     */
    fun openActiveMediaApp(): Pair<Boolean, String?> {
        val pkg = activeController?.packageName ?: _trackState.value.activePackage
        if (pkg.isNullOrBlank()) {
            return false to "No hay reproductor activo para abrir."
        }
        val launchIntent = runCatching {
            context.packageManager.getLaunchIntentForPackage(pkg)
        }.getOrNull()?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (launchIntent == null) {
            AppDiagnosticLogger.logInfo("Música", "La app $pkg no tiene pantalla principal lanzable.")
            return false to "No se puede abrir esta app de música ($pkg)."
        }
        return runCatching {
            context.startActivity(launchIntent)
            true to null
        }.onFailure { err ->
            AppDiagnosticLogger.logError("Música", "Error abriendo $pkg", err)
        }.getOrElse {
            false to "No se pudo abrir la app de música."
        }
    }

    private fun computeCurrentPosition(playback: PlaybackState?, durationMs: Long): Long {
        if (playback == null) return 0L
        var pos = playback.position
        if (playback.state == PlaybackState.STATE_PLAYING) {
            val timeDelta = SystemClock.elapsedRealtime() - playback.lastPositionUpdateTime
            pos += (timeDelta * playback.playbackSpeed).toLong()
        }
        return if (durationMs > 0L) pos.coerceIn(0L, durationMs) else pos.coerceAtLeast(0L)
    }

    private fun sampleTrackState(hasAccess: Boolean) = MusicTrackState(
        title = "Midnight City (Demo)",
        artist = "M83 — Sesión de ejemplo",
        albumArt = null,
        isPlaying = false,
        positionMs = 84_000L,
        durationMs = 243_000L,
        isSampleData = true,
        hasNotificationAccess = hasAccess
    )
}
