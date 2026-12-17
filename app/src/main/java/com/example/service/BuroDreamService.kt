package com.example.service

import android.content.Intent
import android.service.dreams.DreamService
import com.example.MainActivity

/**
 * Integración nativa con el protector de pantalla (Daydream) de Android
 * cuando el teléfono se carga en el buró.
 */
class BuroDreamService : DreamService() {
    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        isInteractive = true
        isFullscreen = true
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP
            )
            putExtra(DockMonitorService.EXTRA_AUTO_DOCKED, true)
        }
        startActivity(intent)
        finish()
    }
}
