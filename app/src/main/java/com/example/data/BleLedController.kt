package com.example.data

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.BluetoothStatusCodes
import android.bluetooth.le.BluetoothLeScanner
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import androidx.core.content.ContextCompat
import com.example.model.BleConnectionState
import com.example.model.BleDiscoveredDevice
import com.example.model.BleGattCharInfo
import com.example.model.BleGattServiceInfo
import com.example.model.BleLogEntry
import com.example.model.BleProtocolVariant
import com.example.model.LedColorCalibration
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Aplica corrección gamma (~2.2), balance por canal RGB y escalado proporcional
 * por brillo para que los colores de pantalla coincidan fielmente con la tira LED
 * y la intensidad responda linealmente aunque el comando de brillo hardware sea ignorado.
 */
fun calibrateAndScaleRgb(
    colorArgb: Int,
    brightness: Float,
    calibration: LedColorCalibration
): Triple<Int, Int, Int> {
    val scale = brightness.coerceIn(0.03f, 1f)
    val gamma = calibration.gamma.coerceIn(1.2f, 3.2f)

    fun mapChannel(raw: Int, gain: Float): Int {
        val normalized = (raw / 255f).coerceIn(0f, 1f)
        val gammaCorrected = normalized.pow(gamma)
        val balanced = (gammaCorrected * gain.coerceIn(0.3f, 1.2f) * scale).coerceIn(0f, 1f)
        return (balanced * 255f).roundToInt().coerceIn(0, 255)
    }

    val r = mapChannel((colorArgb shr 16) and 0xFF, calibration.redGain)
    val g = mapChannel((colorArgb shr 8) and 0xFF, calibration.greenGain)
    val b = mapChannel(colorArgb and 0xFF, calibration.blueGain)
    return Triple(r, g, b)
}

class BleLedController(private val context: Context) {

    private data class QueuedBleWrite(
        val payload: ByteArray,
        val actionLabel: String,
        val expectedPowerState: Boolean?,
        val isContinuous: Boolean,
        val quietLog: Boolean
    )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val bluetoothManager =
        context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val bluetoothAdapter: BluetoothAdapter?
        get() = bluetoothManager?.adapter

    private val _connectionState = MutableStateFlow(BleConnectionState.IDLE)
    val connectionState: StateFlow<BleConnectionState> = _connectionState.asStateFlow()

    private val _discoveredDevices = MutableStateFlow<List<BleDiscoveredDevice>>(emptyList())
    val discoveredDevices: StateFlow<List<BleDiscoveredDevice>> = _discoveredDevices.asStateFlow()

    private val _connectedDeviceName = MutableStateFlow<String?>(null)
    val connectedDeviceName: StateFlow<String?> = _connectedDeviceName.asStateFlow()

    private val _connectedDeviceAddress = MutableStateFlow<String?>(null)
    val connectedDeviceAddress: StateFlow<String?> = _connectedDeviceAddress.asStateFlow()

    private val _services = MutableStateFlow<List<BleGattServiceInfo>>(emptyList())
    val services: StateFlow<List<BleGattServiceInfo>> = _services.asStateFlow()

    private val _writableCharacteristics = MutableStateFlow<List<BleGattCharInfo>>(emptyList())
    val writableCharacteristics: StateFlow<List<BleGattCharInfo>> = _writableCharacteristics.asStateFlow()

    private val _selectedWriteCharUuid = MutableStateFlow<String?>(null)
    val selectedWriteCharUuid: StateFlow<String?> = _selectedWriteCharUuid.asStateFlow()

    private val _protocolVariant = MutableStateFlow(BleProtocolVariant.MOHUAN_69_96)
    val protocolVariant: StateFlow<BleProtocolVariant> = _protocolVariant.asStateFlow()

    private val _logs = MutableStateFlow<List<BleLogEntry>>(emptyList())
    val logs: StateFlow<List<BleLogEntry>> = _logs.asStateFlow()

    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError.asStateFlow()

    private val _isLedPowerOn = MutableStateFlow(false)
    val isLedPowerOn: StateFlow<Boolean> = _isLedPowerOn.asStateFlow()

    private val _hasCompletedMinimalTest = MutableStateFlow(false)
    val hasCompletedMinimalTest: StateFlow<Boolean> = _hasCompletedMinimalTest.asStateFlow()

    private var scanner: BluetoothLeScanner? = null
    private var scanJob: Job? = null
    private var activeGatt: BluetoothGatt? = null
    private var preferredSavedCharUuid: String? = null
    private var hasSessionCharOverride = false

    private val queueMutex = Mutex()
    private val discreteQueue = ArrayDeque<QueuedBleWrite>()
    private var pendingContinuousWrite: QueuedBleWrite? = null
    private var queueProcessorJob: Job? = null
    private var activeWriteAck: CompletableDeferred<Int>? = null

    private var highPriorityActive = false
    private var priorityIdleResetJob: Job? = null

    private val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.getDefault())

    companion object {
        // Confirmada en hardware real OPPO Reno7 + BJ_LED_M: escribir en 0000EE01 (WRITE_NR).
        const val FIXED_WRITE_CHAR_PREFIX = "0000ee01"
        private const val CONTINUOUS_THROTTLE_MS = 30L
        private val PREFERRED_CHAR_PREFIXES = listOf(
            FIXED_WRITE_CHAR_PREFIX,
            "0000fff3",
            "0000ffe1",
            "0000ae01",
            "0000ee03",
            "0000ee02"
        )
        private val CCCD_UUID: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")
    }

    fun requiredPermissions(): Array<String> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(
                Manifest.permission.BLUETOOTH_SCAN,
                Manifest.permission.BLUETOOTH_CONNECT
            )
        } else {
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
        }
    }

    fun hasBlePermissions(): Boolean {
        return requiredPermissions().all { perm ->
            ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED
        }
    }

    fun isBluetoothEnabled(): Boolean = bluetoothAdapter?.isEnabled == true

    fun applySavedPreferences(writeCharUuid: String?, protocol: BleProtocolVariant) {
        preferredSavedCharUuid = writeCharUuid?.takeUnless {
            it.startsWith("0000ee02", ignoreCase = true)
        }
        _protocolVariant.value = protocol
    }

    fun setProtocolVariant(variant: BleProtocolVariant) {
        _protocolVariant.value = variant
        appendLog("Protocolo activo: ${variant.label}")
    }

    fun selectWriteCharacteristic(uuid: String) {
        _selectedWriteCharUuid.value = uuid
        preferredSavedCharUuid = uuid
        hasSessionCharOverride = true
        _lastError.value = null
        appendLog("Característica de escritura seleccionada: ${shortUuid(uuid)}")
    }

    fun clearLogs() {
        _logs.value = emptyList()
    }

    fun markPowerOffStateLocally() {
        _isLedPowerOn.value = false
    }

    @SuppressLint("MissingPermission")
    fun setHighConnectionPriority(enabled: Boolean) {
        val gatt = activeGatt ?: return
        if (!hasBlePermissions()) return
        if (enabled && !highPriorityActive) {
            highPriorityActive = true
            runCatching { gatt.requestConnectionPriority(BluetoothGatt.CONNECTION_PRIORITY_HIGH) }
        } else if (!enabled && highPriorityActive) {
            highPriorityActive = false
            runCatching { gatt.requestConnectionPriority(BluetoothGatt.CONNECTION_PRIORITY_BALANCED) }
        }
    }

    @SuppressLint("MissingPermission")
    fun startScanForBjLed() {
        _lastError.value = null
        if (!hasBlePermissions()) {
            val msg = "Faltan permisos de Bluetooth para escanear."
            _lastError.value = msg
            _connectionState.value = BleConnectionState.ERROR
            appendLog(msg, isError = true)
            return
        }
        val adapter = bluetoothAdapter
        if (adapter == null || !adapter.isEnabled) {
            val msg = "El Bluetooth está apagado. Enciéndelo e inténtalo de nuevo."
            _lastError.value = msg
            _connectionState.value = BleConnectionState.ERROR
            appendLog(msg, isError = true)
            return
        }

        stopScan()
        _discoveredDevices.value = emptyList()
        _connectionState.value = BleConnectionState.SCANNING
        appendLog("Buscando dispositivo BLE 'BJ_LED_M' (10 s)…")

        val leScanner = adapter.bluetoothLeScanner
        if (leScanner == null) {
            val msg = "Escáner BLE no disponible en este dispositivo."
            _lastError.value = msg
            _connectionState.value = BleConnectionState.ERROR
            appendLog(msg, isError = true)
            return
        }
        scanner = leScanner

        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()

        runCatching {
            leScanner.startScan(null, settings, scanCallback)
        }.onFailure { err ->
            val msg = "No se pudo iniciar el escaneo BLE: ${err.message}"
            _lastError.value = msg
            _connectionState.value = BleConnectionState.ERROR
            appendLog(msg, isError = true)
            return
        }

        scanJob = scope.launch {
            delay(10_000L)
            stopScan()
            if (_connectionState.value == BleConnectionState.SCANNING) {
                val target = _discoveredDevices.value.firstOrNull {
                    it.name.contains("BJ_LED", ignoreCase = true)
                }
                if (target != null) {
                    connectToAddress(target.address, target.name)
                } else if (_discoveredDevices.value.isEmpty()) {
                    val msg = "No se encontró BJ_LED_M cerca. Verifica que la tira tenga corriente."
                    _lastError.value = msg
                    _connectionState.value = BleConnectionState.ERROR
                    appendLog(msg, isError = true)
                } else {
                    _connectionState.value = BleConnectionState.IDLE
                    appendLog("Escaneo finalizado. Selecciona un dispositivo de la lista.")
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun stopScan() {
        scanJob?.cancel()
        scanJob = null
        if (hasBlePermissions()) {
            runCatching { scanner?.stopScan(scanCallback) }
        }
    }

    @SuppressLint("MissingPermission")
    fun connectToAddress(address: String, displayName: String? = null) {
        _lastError.value = null
        if (!hasBlePermissions()) {
            val msg = "Faltan permisos Bluetooth para conectar."
            _lastError.value = msg
            _connectionState.value = BleConnectionState.ERROR
            appendLog(msg, isError = true)
            return
        }
        val adapter = bluetoothAdapter
        if (adapter == null || !adapter.isEnabled) {
            val msg = "Enciende Bluetooth antes de conectar."
            _lastError.value = msg
            _connectionState.value = BleConnectionState.ERROR
            appendLog(msg, isError = true)
            return
        }

        stopScan()
        disconnect()

        val device = runCatching { adapter.getRemoteDevice(address) }.getOrNull()
        if (device == null) {
            val msg = "Dirección BLE inválida: $address"
            _lastError.value = msg
            _connectionState.value = BleConnectionState.ERROR
            appendLog(msg, isError = true)
            return
        }

        val resolvedName = displayName ?: runCatching { device.name }.getOrNull() ?: address
        _connectedDeviceName.value = resolvedName
        _connectedDeviceAddress.value = address
        _connectionState.value = BleConnectionState.CONNECTING
        appendLog("Conectando a $resolvedName ($address)…")

        activeGatt = runCatching {
            device.connectGatt(context, false, gattCallback, BluetoothDevice.TRANSPORT_LE)
        }.onFailure { err ->
            val msg = "No se pudo conectar GATT: ${err.message}"
            _lastError.value = msg
            _connectionState.value = BleConnectionState.ERROR
            appendLog(msg, isError = true)
        }.getOrNull()
    }

    @SuppressLint("MissingPermission")
    fun disconnect() {
        priorityIdleResetJob?.cancel()
        highPriorityActive = false
        scope.launch {
            queueMutex.withLock {
                discreteQueue.clear()
                pendingContinuousWrite = null
            }
            activeWriteAck?.cancel()
            activeWriteAck = null
        }
        val gatt = activeGatt
        activeGatt = null
        if (gatt != null && hasBlePermissions()) {
            runCatching {
                gatt.disconnect()
                gatt.close()
            }
        }
        if (_connectionState.value == BleConnectionState.CONNECTED ||
            _connectionState.value == BleConnectionState.CONNECTING ||
            _connectionState.value == BleConnectionState.DISCOVERING
        ) {
            _connectionState.value = BleConnectionState.IDLE
        }
    }

    fun sendPower(on: Boolean): Boolean {
        val bytes = when (_protocolVariant.value) {
            BleProtocolVariant.MOHUAN_69_96 -> if (on) {
                byteArrayOf(0x69, 0x96.toByte(), 0x02, 0x01, 0x01)
            } else {
                byteArrayOf(0x69, 0x96.toByte(), 0x02, 0x01, 0x00)
            }
            BleProtocolVariant.BJ_7E_EF -> if (on) {
                byteArrayOf(0x7E, 0x04, 0x04, 0xF0.toByte(), 0x00, 0x01, 0xFF.toByte(), 0x00, 0xEF.toByte())
            } else {
                byteArrayOf(0x7E, 0x04, 0x04, 0x00, 0x00, 0x00, 0xFF.toByte(), 0x00, 0xEF.toByte())
            }
        }
        if (!on) {
            // Clear any queued stale color/effect frames when explicitly turning off
            scope.launch {
                queueMutex.withLock { pendingContinuousWrite = null }
            }
            setHighConnectionPriority(false)
        }
        return enqueueWrite(
            QueuedBleWrite(
                payload = bytes,
                actionLabel = if (on) "Encender" else "Apagar",
                expectedPowerState = on,
                isContinuous = false,
                quietLog = false
            )
        )
    }

    fun sendColor(
        colorArgb: Int,
        brightness: Float,
        calibration: LedColorCalibration = LedColorCalibration(),
        isContinuousUpdate: Boolean = false
    ): Boolean {
        val scale = brightness.coerceIn(0.03f, 1f)
        val (r, g, b) = calibrateAndScaleRgb(colorArgb, scale, calibration)
        val briPercent = (scale * 100f).toInt().coerceIn(1, 100)

        val bytes = when (_protocolVariant.value) {
            BleProtocolVariant.MOHUAN_69_96 -> byteArrayOf(
                0x69,
                0x96.toByte(),
                0x05,
                0x02,
                r.toByte(),
                g.toByte(),
                b.toByte(),
                briPercent.toByte()
            )
            BleProtocolVariant.BJ_7E_EF -> byteArrayOf(
                0x7E,
                0x07,
                0x05,
                0x03,
                r.toByte(),
                g.toByte(),
                b.toByte(),
                0x10,
                0xEF.toByte()
            )
        }

        if (isContinuousUpdate) {
            boostPriorityBriefly()
        }

        return enqueueWrite(
            QueuedBleWrite(
                payload = bytes,
                actionLabel = "Color RGB($r,$g,$b)",
                expectedPowerState = true,
                isContinuous = isContinuousUpdate,
                quietLog = isContinuousUpdate
            )
        )
    }

    private fun boostPriorityBriefly() {
        setHighConnectionPriority(true)
        priorityIdleResetJob?.cancel()
        priorityIdleResetJob = scope.launch {
            delay(3_000L)
            setHighConnectionPriority(false)
        }
    }

    private fun enqueueWrite(item: QueuedBleWrite): Boolean {
        if (activeGatt == null || _connectionState.value != BleConnectionState.CONNECTED) {
            if (!item.isContinuous) {
                val msg = "No se puede enviar '${item.actionLabel}': la tira no está conectada."
                _lastError.value = msg
                appendLog(msg, isError = true)
            }
            return false
        }

        scope.launch {
            queueMutex.withLock {
                if (item.isContinuous) {
                    // Coalescing: drop stale intermediate slider/effect frames and keep only latest
                    pendingContinuousWrite = item
                } else {
                    if (discreteQueue.size < 12) {
                        discreteQueue.addLast(item)
                    }
                }
            }
            ensureQueueProcessorRunning()
        }
        return true
    }

    private fun ensureQueueProcessorRunning() {
        if (queueProcessorJob?.isActive == true) return
        queueProcessorJob = scope.launch {
            while (isActive) {
                val nextItem = queueMutex.withLock {
                    when {
                        discreteQueue.isNotEmpty() -> discreteQueue.removeFirst()
                        pendingContinuousWrite != null -> {
                            val latest = pendingContinuousWrite
                            pendingContinuousWrite = null
                            latest
                        }
                        else -> null
                    }
                } ?: break

                executeBleWrite(nextItem)
                delay(CONTINUOUS_THROTTLE_MS)
            }
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun executeBleWrite(item: QueuedBleWrite) {
        val gatt = activeGatt
        if (gatt == null || _connectionState.value != BleConnectionState.CONNECTED) {
            return
        }
        if (!hasBlePermissions()) {
            val msg = "Sin permiso BLUETOOTH_CONNECT para escribir."
            _lastError.value = msg
            appendLog(msg, isError = true)
            return
        }

        val targetUuid = _selectedWriteCharUuid.value
        val targetChar = gatt.services
            .flatMap { it.characteristics }
            .firstOrNull { it.uuid.toString().equals(targetUuid, ignoreCase = true) }

        if (targetChar == null) {
            val msg = "No hay característica de escritura válida seleccionada."
            _lastError.value = msg
            appendLog(msg, isError = true)
            return
        }

        val props = targetChar.properties
        // Prefer WRITE_NR (0000EE01) for instant non-blocking light control & smooth effects
        val useNoResponse = (props and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE) != 0
        val writeType = if (useNoResponse) {
            BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
        } else {
            BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
        }

        val hex = item.payload.joinToString(" ") { "%02X".format(it) }
        if (!item.quietLog) {
            appendLog("TX (${item.actionLabel}) -> [$hex] en ${shortUuid(targetChar.uuid.toString())}")
        }

        if (useNoResponse) {
            val success = attemptWriteNoResponse(gatt, targetChar, item.payload, writeType)
            if (success) {
                item.expectedPowerState?.let { _isLedPowerOn.value = it }
                _hasCompletedMinimalTest.value = true
                _lastError.value = null
            } else if (!item.isContinuous) {
                val msg = "Android rechazó la escritura rápida en ${shortUuid(targetChar.uuid.toString())}."
                _lastError.value = msg
                appendLog(msg, isError = true)
            }
            return
        }

        // Fallback for characteristics that only support WRITE_TYPE_DEFAULT
        val ack = CompletableDeferred<Int>()
        activeWriteAck = ack
        _lastError.value = null

        val initiated = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                gatt.writeCharacteristic(targetChar, item.payload, writeType) ==
                    BluetoothStatusCodes.SUCCESS
            } else {
                @Suppress("DEPRECATION")
                targetChar.writeType = writeType
                @Suppress("DEPRECATION")
                targetChar.value = item.payload
                @Suppress("DEPRECATION")
                gatt.writeCharacteristic(targetChar)
            }
        }.getOrDefault(false)

        if (!initiated) {
            activeWriteAck = null
            if (!item.isContinuous) {
                val msg = "Android rechazó la escritura en ${shortUuid(targetChar.uuid.toString())}."
                _lastError.value = msg
                appendLog(msg, isError = true)
            }
            return
        }

        val status = withTimeoutOrNull(1_200L) { ack.await() }
        if (activeWriteAck === ack) {
            activeWriteAck = null
        }

        when {
            status == BluetoothGatt.GATT_SUCCESS -> {
                item.expectedPowerState?.let { _isLedPowerOn.value = it }
                _hasCompletedMinimalTest.value = true
                _lastError.value = null
                if (!item.quietLog) {
                    appendLog("RX <- GATT_SUCCESS en ${shortUuid(targetChar.uuid.toString())}")
                }
            }
            status != null && !item.isContinuous -> {
                val msg = "Error de escritura GATT (status $status) en ${shortUuid(targetChar.uuid.toString())}."
                _lastError.value = msg
                appendLog(msg, isError = true)
            }
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun attemptWriteNoResponse(
        gatt: BluetoothGatt,
        targetChar: BluetoothGattCharacteristic,
        payload: ByteArray,
        writeType: Int
    ): Boolean {
        for (attempt in 0..1) {
            val ok = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    gatt.writeCharacteristic(targetChar, payload, writeType) ==
                        BluetoothStatusCodes.SUCCESS
                } else {
                    @Suppress("DEPRECATION")
                    targetChar.writeType = writeType
                    @Suppress("DEPRECATION")
                    targetChar.value = payload
                    @Suppress("DEPRECATION")
                    gatt.writeCharacteristic(targetChar)
                }
            }.getOrDefault(false)
            if (ok) return true
            if (attempt == 0) delay(28L)
        }
        return false
    }

    private val scanCallback = object : ScanCallback() {
        @SuppressLint("MissingPermission")
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            val device = result.device ?: return
            val name = runCatching {
                result.scanRecord?.deviceName ?: device.name
            }.getOrNull()?.takeIf { it.isNotBlank() } ?: return

            val entry = BleDiscoveredDevice(
                name = name,
                address = device.address,
                rssi = result.rssi
            )

            scope.launch {
                val current = _discoveredDevices.value.toMutableList()
                val existingIdx = current.indexOfFirst { it.address == entry.address }
                if (existingIdx >= 0) {
                    current[existingIdx] = entry
                } else {
                    current.add(entry)
                    appendLog("Encontrado: $name (${device.address}, ${result.rssi} dBm)")
                }
                current.sortByDescending {
                    if (it.name.equals("BJ_LED_M", ignoreCase = true)) 1000
                    else if (it.name.contains("BJ_LED", ignoreCase = true) ||
                        it.name.contains("Mohuan", ignoreCase = true)
                    ) 500
                    else it.rssi
                }
                _discoveredDevices.value = current

                if (name.equals("BJ_LED_M", ignoreCase = true) &&
                    _connectionState.value == BleConnectionState.SCANNING
                ) {
                    connectToAddress(device.address, name)
                }
            }
        }

        override fun onScanFailed(errorCode: Int) {
            scope.launch {
                val msg = "Fallo en escaneo BLE (código $errorCode)."
                _lastError.value = msg
                _connectionState.value = BleConnectionState.ERROR
                appendLog(msg, isError = true)
            }
        }
    }

    private val gattCallback = object : BluetoothGattCallback() {
        @SuppressLint("MissingPermission")
        override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
            scope.launch {
                if (status != BluetoothGatt.GATT_SUCCESS && newState != BluetoothProfile.STATE_CONNECTED) {
                    val msg = "Conexión BLE cerrada/fallida (status $status)."
                    _lastError.value = msg
                    _connectionState.value = BleConnectionState.ERROR
                    appendLog(msg, isError = true)
                    runCatching { gatt.close() }
                    if (activeGatt == gatt) activeGatt = null
                    return@launch
                }

                when (newState) {
                    BluetoothProfile.STATE_CONNECTED -> {
                        _connectionState.value = BleConnectionState.DISCOVERING
                        appendLog("GATT conectado. Descubriendo servicios…")
                        runCatching { gatt.discoverServices() }
                    }
                    BluetoothProfile.STATE_DISCONNECTED -> {
                        _connectionState.value = BleConnectionState.IDLE
                        appendLog("Tira desconectada.")
                        runCatching { gatt.close() }
                        if (activeGatt == gatt) activeGatt = null
                    }
                }
            }
        }

        @SuppressLint("MissingPermission")
        override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
            scope.launch {
                if (status != BluetoothGatt.GATT_SUCCESS) {
                    val msg = "Error al descubrir servicios GATT (status $status)."
                    _lastError.value = msg
                    _connectionState.value = BleConnectionState.ERROR
                    appendLog(msg, isError = true)
                    return@launch
                }

                val serviceInfos = mutableListOf<BleGattServiceInfo>()
                val writables = mutableListOf<BleGattCharInfo>()
                var notifyCandidate: BluetoothGattCharacteristic? = null

                gatt.services.forEach { service ->
                    val svcUuid = service.uuid.toString()
                    appendLog("SVC ${shortUuid(svcUuid)}")
                    val charInfos = service.characteristics.map { ch ->
                        val chUuid = ch.uuid.toString()
                        val props = ch.properties
                        val propLabels = buildList {
                            if ((props and BluetoothGattCharacteristic.PROPERTY_READ) != 0) add("READ")
                            if ((props and BluetoothGattCharacteristic.PROPERTY_WRITE) != 0) add("WRITE")
                            if ((props and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE) != 0) add("WRITE_NR")
                            if ((props and BluetoothGattCharacteristic.PROPERTY_NOTIFY) != 0) {
                                add("NOTIFY")
                                if (notifyCandidate == null) notifyCandidate = ch
                            }
                            if ((props and BluetoothGattCharacteristic.PROPERTY_INDICATE) != 0) add("INDICATE")
                        }
                        val writable = (props and (
                            BluetoothGattCharacteristic.PROPERTY_WRITE or
                                BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE
                            )) != 0
                        val propsText = propLabels.ifEmpty { listOf("NONE") }.joinToString("|")
                        appendLog("  CHR ${shortUuid(chUuid)} [$propsText]")
                        val info = BleGattCharInfo(
                            serviceUuid = svcUuid,
                            uuid = chUuid,
                            propertiesText = propsText,
                            isWritable = writable
                        )
                        if (writable) writables.add(info)
                        info
                    }
                    serviceInfos.add(BleGattServiceInfo(svcUuid, charInfos))
                }

                _services.value = serviceInfos
                _writableCharacteristics.value = writables

                notifyCandidate?.let { ch ->
                    runCatching {
                        gatt.setCharacteristicNotification(ch, true)
                        ch.getDescriptor(CCCD_UUID)?.let { desc ->
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                gatt.writeDescriptor(desc, BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE)
                            } else {
                                @Suppress("DEPRECATION")
                                desc.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                                @Suppress("DEPRECATION")
                                gatt.writeDescriptor(desc)
                            }
                        }
                    }
                }

                if (writables.isEmpty()) {
                    val msg = "No se encontró ninguna característica de escritura en esta tira."
                    _lastError.value = msg
                    _connectionState.value = BleConnectionState.ERROR
                    appendLog(msg, isError = true)
                    return@launch
                }

                val fixedEe01 = writables.firstOrNull {
                    it.uuid.startsWith(FIXED_WRITE_CHAR_PREFIX, ignoreCase = true)
                }
                val savedNonEe02 = preferredSavedCharUuid?.let { saved ->
                    writables.firstOrNull { it.uuid.equals(saved, ignoreCase = true) }
                }
                val preferred = if (hasSessionCharOverride && savedNonEe02 != null) {
                    savedNonEe02
                } else {
                    fixedEe01 ?: savedNonEe02 ?: writables.firstOrNull { ch ->
                        PREFERRED_CHAR_PREFIXES.any { prefix ->
                            ch.uuid.startsWith(prefix, ignoreCase = true)
                        }
                    } ?: writables.first()
                }

                _selectedWriteCharUuid.value = preferred.uuid
                _connectionState.value = BleConnectionState.CONNECTED
                _lastError.value = null
                appendLog("Listo. Escritura en ${shortUuid(preferred.uuid)} (${preferred.propertiesText})")
            }
        }

        override fun onCharacteristicWrite(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            status: Int
        ) {
            scope.launch {
                activeWriteAck?.complete(status)
            }
        }

        @Deprecated("Deprecated in API 33")
        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic
        ) {
            @Suppress("DEPRECATION")
            val bytes = characteristic.value ?: return
            val hex = bytes.joinToString(" ") { "%02X".format(it) }
            scope.launch {
                appendLog("NOTIFY ${shortUuid(characteristic.uuid.toString())}: [$hex]")
            }
        }

        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray
        ) {
            val hex = value.joinToString(" ") { "%02X".format(it) }
            scope.launch {
                appendLog("NOTIFY ${shortUuid(characteristic.uuid.toString())}: [$hex]")
            }
        }
    }

    private fun appendLog(message: String, isError: Boolean = false) {
        if (isError) {
            AppDiagnosticLogger.logError("Bluetooth BLE", message)
        }
        val entry = BleLogEntry(
            timestamp = timeFormat.format(Date()),
            message = message,
            isError = isError
        )
        _logs.value = (_logs.value + entry).takeLast(80)
    }

    private fun shortUuid(uuid: String): String {
        return if (uuid.length >= 8) uuid.substring(0, 8).uppercase(Locale.ROOT) else uuid
    }
}
