package com.example.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

data class RemoteVersionInfo(
    val versionName: String,
    val versionCode: Int,
    val apkUrl: String
)

sealed interface OtaStatus {
    data object Idle : OtaStatus
    data object Checking : OtaStatus
    data class UpToDate(val currentName: String, val currentCode: Int) : OtaStatus
    data class UpdateAvailable(val remote: RemoteVersionInfo) : OtaStatus
    data class Downloading(val progressPercent: Int, val remote: RemoteVersionInfo) : OtaStatus
    data class ReadyToInstall(val apkFile: File, val remote: RemoteVersionInfo) : OtaStatus
    data class Error(val message: String) : OtaStatus
}

class OtaUpdateRepository(private val context: Context) {

    companion object {
        const val VERSION_JSON_URL =
            "https://raw.githubusercontent.com/daur2221-hub/reloj-buro/main/version.json"
    }

    private val _status = MutableStateFlow<OtaStatus>(OtaStatus.Idle)
    val status: StateFlow<OtaStatus> = _status.asStateFlow()

    fun canInstallUnknownApps(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching { context.packageManager.canRequestPackageInstalls() }.getOrDefault(false)
        } else {
            true
        }
    }

    fun openInstallUnknownAppsSettings() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(intent) }
                .onFailure { err ->
                    AppDiagnosticLogger.logError("OTA", "No se pudo abrir permiso de apps desconocidas", err)
                }
        }
    }

    suspend fun checkForUpdates() = withContext(Dispatchers.IO) {
        _status.value = OtaStatus.Checking
        try {
            val conn = (URL(VERSION_JSON_URL).openConnection() as HttpURLConnection).apply {
                connectTimeout = 7_000
                readTimeout = 7_000
                instanceFollowRedirects = true
                requestMethod = "GET"
                setRequestProperty("Cache-Control", "no-cache")
            }

            val code = conn.responseCode
            if (code !in 200..299) {
                conn.disconnect()
                val msg = "No se pudo leer version.json (HTTP $code)."
                _status.value = OtaStatus.Error(msg)
                AppDiagnosticLogger.logError("OTA", msg)
                return@withContext
            }

            val body = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()

            val json = JSONObject(body)
            val remoteName = json.getString("versionName")
            val remoteCode = json.getInt("versionCode")
            val apkUrl = json.getString("apkUrl")
            val remote = RemoteVersionInfo(remoteName, remoteCode, apkUrl)

            if (remoteCode > BuildConfig.VERSION_CODE) {
                _status.value = OtaStatus.UpdateAvailable(remote)
                AppDiagnosticLogger.logInfo("OTA", "Nueva versión disponible: $remoteName ($remoteCode)")
            } else {
                _status.value = OtaStatus.UpToDate(BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE)
            }
        } catch (t: Throwable) {
            val msg = "Error al buscar actualización: ${t.message ?: t.javaClass.simpleName}"
            _status.value = OtaStatus.Error(msg)
            AppDiagnosticLogger.logError("OTA", "Fallo al consultar version.json", t)
        }
    }

    suspend fun downloadAndInstall(remote: RemoteVersionInfo) = withContext(Dispatchers.IO) {
        if (!canInstallUnknownApps()) {
            val msg = "Falta el permiso para instalar apps desconocidas."
            _status.value = OtaStatus.Error(msg)
            AppDiagnosticLogger.logError("OTA", msg)
            return@withContext
        }

        _status.value = OtaStatus.Downloading(0, remote)
        try {
            val otaDir = File(context.cacheDir, "ota").apply { mkdirs() }
            val targetApk = File(otaDir, "buro-${remote.versionName}.apk")
            if (targetApk.exists()) targetApk.delete()

            val conn = openConnectionFollowingRedirects(remote.apkUrl)
            val respCode = conn.responseCode
            if (respCode !in 200..299) {
                conn.disconnect()
                val msg = "No se pudo descargar el APK (HTTP $respCode)."
                _status.value = OtaStatus.Error(msg)
                AppDiagnosticLogger.logError("OTA", msg)
                return@withContext
            }

            val totalBytes = conn.contentLengthLong
            var downloadedBytes = 0L
            conn.inputStream.use { input ->
                FileOutputStream(targetApk).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        output.write(buffer, 0, read)
                        downloadedBytes += read
                        if (totalBytes > 0) {
                            val pct = ((downloadedBytes * 100L) / totalBytes).toInt().coerceIn(0, 100)
                            _status.value = OtaStatus.Downloading(pct, remote)
                        }
                    }
                }
            }
            conn.disconnect()

            _status.value = OtaStatus.ReadyToInstall(targetApk, remote)
            AppDiagnosticLogger.logInfo("OTA", "APK descargado (${downloadedBytes / 1024} KB). Abriendo instalador.")
            launchSystemInstaller(targetApk)
        } catch (t: Throwable) {
            val msg = "Error descargando actualización: ${t.message ?: t.javaClass.simpleName}"
            _status.value = OtaStatus.Error(msg)
            AppDiagnosticLogger.logError("OTA", "Fallo descarga OTA", t)
        }
    }

    fun launchSystemInstaller(apkFile: File) {
        runCatching {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(intent)
        }.onFailure { err ->
            val msg = "No se pudo abrir el instalador del sistema: ${err.message}"
            _status.value = OtaStatus.Error(msg)
            AppDiagnosticLogger.logError("OTA", msg, err)
        }
    }

    private fun openConnectionFollowingRedirects(initialUrl: String): HttpURLConnection {
        var currentUrl = initialUrl
        repeat(6) {
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 10_000
                readTimeout = 20_000
                instanceFollowRedirects = false
                requestMethod = "GET"
            }
            val code = conn.responseCode
            if (code in 300..399) {
                val location = conn.getHeaderField("Location")
                conn.disconnect()
                if (!location.isNullOrBlank()) {
                    currentUrl = URL(URL(currentUrl), location).toString()
                    return@repeat
                }
            }
            return conn
        }
        return (URL(currentUrl).openConnection() as HttpURLConnection).apply {
            connectTimeout = 10_000
            readTimeout = 20_000
            instanceFollowRedirects = true
        }
    }
}
