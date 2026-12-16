package com.example.service

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

/**
 * Token de servicio requerido por Android MediaSessionManager para leer
 * la carátula y los controles multimedia del sistema.
 * No almacena ni muestra notificaciones en la app.
 */
class BuroNotificationListener : NotificationListenerService() {
    override fun onNotificationPosted(sbn: StatusBarNotification?) = Unit
    override fun onNotificationRemoved(sbn: StatusBarNotification?) = Unit
}
