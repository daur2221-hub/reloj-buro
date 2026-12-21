package com.example.data

import android.app.Activity
import android.app.ActivityOptions
import android.app.KeyguardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Build
import android.os.Bundle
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
     * sin asumir ningún paquete concreto. Soporta pantalla bloqueada y desbloqueada:
     * 1) `MediaController.sessionActivity` (PendingIntent oficial del reproductor)
     * 2) `PackageManager.getLaunchIntentForPackage(pkg)` (visible vía `<queries>`)
     * 3) `queryIntentActivities` explícito (`LAUNCHER` / `APP_MUSIC`) dentro de `pkg`
     *
     * Nunca expone el nombre técnico del paquete en el mensaje de pantalla; registra
     * la causa técnica completa en `AppDiagnosticLogger`.
     */
    fun openActiveMediaApp(
        activity: Activity? = null,
        onError: ((String) -> Unit)? = null
    ): Pair<Boolean, String?> {
        // Refresca sesiones si no había controlador vinculado (ej. app recién iniciada o tras desbloqueo).
        if (activeController == null && hasNotificationListenerAccess()) {
            refreshSessions()
        }

        val controller = activeController
        val pkg = controller?.packageName ?: _trackState.value.activePackage
        if (pkg.isNullOrBlank()) {
            AppDiagnosticLogger.logInfo("Música", "openActiveMediaApp: sin sesión multimedia activa ni paquete registrado.")
            return false to "No hay una app de música activa para abrir."
        }

        val km = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        val isLocked = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP_MR1) {
            km?.isDeviceLocked == true || km?.isKeyguardLocked == true
        } else {
            km?.isKeyguardLocked == true
        }

        val launchNow: () -> Pair<Boolean, String?> = {
            performMediaAppLaunch(controller = controller, pkg = pkg, isLocked = isLocked)
        }

        if (isLocked && activity != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            var callbackHandled = false
            AppDiagnosticLogger.logInfo("Música", "Pantalla bloqueada; solicitando desbloqueo para abrir $pkg.")
            val requested = runCatching {
                km?.requestDismissKeyguard(
                    activity,
                    object : KeyguardManager.KeyguardDismissCallback() {
                        override fun onDismissSucceeded() {
                            if (callbackHandled) return
                            callbackHandled = true
                            val (ok, err) = performMediaAppLaunch(
                                controller = activeController ?: controller,
                                pkg = pkg,
                                isLocked = false
                            )
                            if (!ok && err != null) {
                                onError?.invoke(err)
                            }
                        }

                        override fun onDismissCancelled() {
                            if (callbackHandled) return
                            callbackHandled = true
                            AppDiagnosticLogger.logInfo("Música", "Desbloqueo cancelado por el usuario al intentar abrir $pkg.")
                            onError?.invoke("Desbloquea el teléfono para abrir el reproductor.")
                        }

                        override fun onDismissError() {
                            if (callbackHandled) return
                            callbackHandled = true
                            AppDiagnosticLogger.logInfo("Música", "Error al solicitar desbloqueo para abrir $pkg; intentando lanzar directo.")
                            val (ok, err) = performMediaAppLaunch(
                                controller = activeController ?: controller,
                                pkg = pkg,
                                isLocked = true
                            )
                            if (!ok && err != null) {
                                onError?.invoke(err)
                            }
                        }
                    }
                )
            }.onFailure { err ->
                AppDiagnosticLogger.logError("Música", "No se pudo invocar requestDismissKeyguard para $pkg", err)
            }.isSuccess
            if (requested) {
                return true to null
            }
        }

        return launchNow()
    }

    private fun performMediaAppLaunch(
        controller: MediaController?,
        pkg: String,
        isLocked: Boolean
    ): Pair<Boolean, String?> {
        // Estrategia 1: PendingIntent oficial de la sesión multimedia activa (sessionActivity).
        val sessionActivity = runCatching { controller?.sessionActivity }.getOrNull()
        if (sessionActivity != null) {
            val balOptions: Bundle? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                ActivityOptions.makeBasic()
                    .setPendingIntentBackgroundActivityStartMode(
                        ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED
                    )
                    .toBundle()
            } else {
                null
            }
            val piResult = runCatching {
                if (balOptions != null) {
                    sessionActivity.send(context, 0, null, null, null, null, balOptions)
                } else {
                    sessionActivity.send()
                }
            }
            if (piResult.isSuccess) {
                AppDiagnosticLogger.logInfo("Música", "Abierto $pkg vía sessionActivity (bloqueada=$isLocked).")
                return true to null
            } else {
                AppDiagnosticLogger.logError(
                    "Música",
                    "Fallo sessionActivity para $pkg (bloqueada=$isLocked), intentando fallback",
                    piResult.exceptionOrNull()
                )
            }
        } else {
            AppDiagnosticLogger.logInfo("Música", "$pkg no expuso sessionActivity; usando intent lanzable.")
        }

        // Estrategia 2: getLaunchIntentForPackage (resuelto gracias a <queries> en AndroidManifest).
        val directIntent = runCatching {
            context.packageManager.getLaunchIntentForPackage(pkg)
        }.onFailure { err ->
            AppDiagnosticLogger.logError("Música", "Error en getLaunchIntentForPackage($pkg)", err)
        }.getOrNull()?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        }

        if (directIntent != null) {
            val startResult = runCatching { context.startActivity(directIntent) }
            if (startResult.isSuccess) {
                AppDiagnosticLogger.logInfo("Música", "Abierto $pkg vía getLaunchIntentForPackage (bloqueada=$isLocked).")
                return true to null
            } else {
                AppDiagnosticLogger.logError(
                    "Música",
                    "Fallo startActivity(getLaunchIntentForPackage) para $pkg",
                    startResult.exceptionOrNull()
                )
            }
        }

        // Estrategia 3: búsqueda explícita de actividad LAUNCHER o APP_MUSIC dentro del mismo paquete.
        val resolvedFallbackIntent = findPackageFallbackIntent(pkg)
        if (resolvedFallbackIntent != null) {
            val fallbackResult = runCatching { context.startActivity(resolvedFallbackIntent) }
            if (fallbackResult.isSuccess) {
                AppDiagnosticLogger.logInfo("Música", "Abierto $pkg vía fallback explícito (${resolvedFallbackIntent.component}).")
                return true to null
            } else {
                AppDiagnosticLogger.logError(
                    "Música",
                    "Fallo startActivity(fallback explícito) para $pkg",
                    fallbackResult.exceptionOrNull()
                )
            }
        }

        AppDiagnosticLogger.logInfo(
            "Música",
            "No fue posible abrir $pkg tras intentar sessionActivity, getLaunchIntentForPackage y queryIntentActivities (bloqueada=$isLocked)."
        )
        return false to "No se pudo abrir la app de música en este momento."
    }

    private fun findPackageFallbackIntent(pkg: String): Intent? {
        val pm = context.packageManager
        val candidates = listOf(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setPackage(pkg),
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_MUSIC).setPackage(pkg)
        )
        for (probe in candidates) {
            val resolveInfo = runCatching { pm.queryIntentActivities(probe, 0) }.getOrNull()?.firstOrNull()
            if (resolveInfo?.activityInfo != null) {
                return Intent(probe).apply {
                    component = ComponentName(resolveInfo.activityInfo.packageName, resolveInfo.activityInfo.name)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
                }
            }
        }
        return null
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
