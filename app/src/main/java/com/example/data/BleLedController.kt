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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

class BleLedController(private val context: Context) {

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
    private var writeTimeoutJob: Job? = null
    private var activeGatt: BluetoothGatt? = null
    private var preferredSavedCharUuid: String? = null
    private var awaitingWriteAck = false
    private var pendingPowerState: Boolean? = null

    private val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.getDefault())

    companion object {
        private val PREFERRED_CHAR_PREFIXES = listOf(
            "0000ee02",
            "0000ee03",
            "0000fff3",
            "0000ffe1",
            "0000ae01",
            "0000ff01"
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
        preferredSavedCharUuid = writeCharUuid
        _protocolVariant.value = protocol
    }

    fun setProtocolVariant(variant: BleProtocolVariant) {
        _protocolVariant.value = variant
        appendLog("Protocolo activo: ${variant.label}")
    }

    fun selectWriteCharacteristic(uuid: String) {
        _selectedWriteCharUuid.value = uuid
        preferredSavedCharUuid = uuid
        _lastError.value = null
        appendLog("Característica de escritura seleccionada: ${shortUuid(uuid)}")
    }

    fun clearLogs() {
        _logs.value = emptyList()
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
        writeTimeoutJob?.cancel()
        awaitingWriteAck = false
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
        pendingPowerState = on
        return writeBytes(bytes, if (on) "Encender" else "Apagar")
    }

    fun sendColor(colorArgb: Int, brightness: Float): Boolean {
        val scale = brightness.coerceIn(0.05f, 1f)
        val r = (Color.red(colorArgb) * scale).toInt().coerceIn(0, 255)
        val g = (Color.green(colorArgb) * scale).toInt().coerceIn(0, 255)
        val b = (Color.blue(colorArgb) * scale).toInt().coerceIn(0, 255)
        val briPercent = (scale * 100).toInt().coerceIn(1, 100)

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
        pendingPowerState = true
        return writeBytes(bytes, "Color RGB($r,$g,$b)")
    }

    @SuppressLint("MissingPermission")
    private fun writeBytes(payload: ByteArray, actionLabel: String): Boolean {
        val gatt = activeGatt
        if (gatt == null || _connectionState.value != BleConnectionState.CONNECTED) {
            val msg = "No se puede enviar '$actionLabel': la tira no está conectada."
            _lastError.value = msg
            appendLog(msg, isError = true)
            return false
        }
        if (!hasBlePermissions()) {
            val msg = "Sin permiso BLUETOOTH_CONNECT para escribir."
            _lastError.value = msg
            appendLog(msg, isError = true)
            return false
        }

        val targetUuid = _selectedWriteCharUuid.value
        val targetChar = gatt.services
            .flatMap { it.characteristics }
            .firstOrNull { it.uuid.toString().equals(targetUuid, ignoreCase = true) }

        if (targetChar == null) {
            val msg = "No hay característica de escritura válida seleccionada."
            _lastError.value = msg
            appendLog(msg, isError = true)
            return false
        }

        val props = targetChar.properties
        val writeType = when {
            (props and BluetoothGattCharacteristic.PROPERTY_WRITE) != 0 ->
                BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
            (props and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE) != 0 ->
                BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
            else -> BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
        }

        val hex = payload.joinToString(" ") { "%02X".format(it) }
        appendLog("TX ($actionLabel) -> [$hex] en ${shortUuid(targetChar.uuid.toString())}")

        awaitingWriteAck = true
        _lastError.value = null

        val initiated = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            gatt.writeCharacteristic(targetChar, payload, writeType) ==
                BluetoothGatt.GATT_SUCCESS
        } else {
            @Suppress("DEPRECATION")
            targetChar.writeType = writeType
            @Suppress("DEPRECATION")
            targetChar.value = payload
            @Suppress("DEPRECATION")
            gatt.writeCharacteristic(targetChar)
        }

        if (!initiated) {
            awaitingWriteAck = false
            val msg = "Android rechazó la escritura en ${shortUuid(targetChar.uuid.toString())}. Prueba otra característica."
            _lastError.value = msg
            appendLog(msg, isError = true)
            return false
        }

        writeTimeoutJob?.cancel()
        writeTimeoutJob = scope.launch {
            delay(2_500L)
            if (awaitingWriteAck) {
                awaitingWriteAck = false
                val msg = "Sin confirmación GATT tras enviar '$actionLabel'. Selecciona otra característica o protocolo."
                _lastError.value = msg
                appendLog(msg, isError = true)
            }
        }
        return true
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

                // Enable notifications on first notify char if present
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

                val preferred = writables.firstOrNull {
                    it.uuid.equals(preferredSavedCharUuid, ignoreCase = true)
                } ?: writables.firstOrNull { ch ->
                    PREFERRED_CHAR_PREFIXES.any { prefix ->
                        ch.uuid.startsWith(prefix, ignoreCase = true)
                    }
                } ?: writables.first()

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
                writeTimeoutJob?.cancel()
                awaitingWriteAck = false
                if (status == BluetoothGatt.GATT_SUCCESS) {
                    pendingPowerState?.let { _isLedPowerOn.value = it }
                    pendingPowerState = null
                    _hasCompletedMinimalTest.value = true
                    _lastError.value = null
                    appendLog("RX <- GATT_SUCCESS en ${shortUuid(characteristic.uuid.toString())}")
                } else {
                    pendingPowerState = null
                    val msg = "Error de escritura GATT (status $status) en ${shortUuid(characteristic.uuid.toString())}. Prueba otra característica."
                    _lastError.value = msg
                    appendLog(msg, isError = true)
                }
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
