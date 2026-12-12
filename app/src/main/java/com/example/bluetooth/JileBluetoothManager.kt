package com.example.bluetooth

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.BluetoothSocket
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.example.dsp.DspConfiguration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

enum class BtTransportType(val label: String) {
    CLASSIC_SPP("Classic SPP"),
    BLE_GATT("BLE GATT"),
    LOOPBACK_TEST("Loopback Test")
}

enum class BtConnectionState(val label: String) {
    DISCONNECTED("ยังไม่เชื่อมต่อ"),
    SCANNING("กำลังค้นหาอุปกรณ์ Jile..."),
    CONNECTING("กำลังเชื่อมต่อ..."),
    CONNECTED("เชื่อมต่อ Jile DSP แล้ว"),
    ERROR("เชื่อมต่อไม่สำเร็จ")
}

data class DiscoveredBtDevice(
    val name: String,
    val address: String,
    val rssi: Int? = null,
    val isPaired: Boolean = false,
    val isBle: Boolean = false,
    val isLikelyJile: Boolean = false
)

data class BtLogEntry(
    val timestamp: String,
    val direction: String, // "TX", "RX", "SYS"
    val message: String
)

data class BluetoothUiState(
    val connectionState: BtConnectionState = BtConnectionState.DISCONNECTED,
    val transportType: BtTransportType = BtTransportType.CLASSIC_SPP,
    val connectedDeviceName: String? = null,
    val connectedDeviceAddress: String? = null,
    val isBluetoothEnabled: Boolean = false,
    val hasPermissions: Boolean = false,
    val isScanning: Boolean = false,
    val autoSyncOnTune: Boolean = true,
    val devices: List<DiscoveredBtDevice> = emptyList(),
    val txPacketCount: Int = 0,
    val rxPacketCount: Int = 0,
    val logs: List<BtLogEntry> = emptyList(),
    val lastError: String? = null
)

/**
 * Manages real Android Bluetooth Classic (RFCOMM SPP) and BLE GATT communication
 * with Jile Car Audio DSP hardware units, plus an explicit Loopback Test mode for protocol verification.
 */
class JileBluetoothManager(private val context: Context) {

    companion object {
        private val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
        // Common BLE UART / Transparent serial service UUIDs used by car audio DSP BLE modules
        private val KNOWN_WRITE_CHAR_UUIDS = setOf(
            UUID.fromString("6E400002-B5A3-F393-E0A9-E50E24DCCA9E"), // Nordic UART RX
            UUID.fromString("0000FFE1-0000-1000-8000-00805F9B34FB"), // HM-10 / JDY / Telink
            UUID.fromString("0000FFF2-0000-1000-8000-00805F9B34FB"), // Generic DSP GATT
            UUID.fromString("49535343-8841-43F4-A8D4-ECBE34729BB3")  // Microchip ISSC
        )
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val btManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val btAdapter: BluetoothAdapter? = btManager?.adapter

    private val _uiState = MutableStateFlow(BluetoothUiState())
    val uiState: StateFlow<BluetoothUiState> = _uiState.asStateFlow()

    private var sppSocket: BluetoothSocket? = null
    private var sppOut: OutputStream? = null
    private var sppIn: InputStream? = null
    private var bleGatt: BluetoothGatt? = null
    private var bleWriteChar: BluetoothGattCharacteristic? = null
    private var discoveryRegistered = false

    private val timeFmt = SimpleDateFormat("HH:mm:ss", Locale.US)

    private val classicDiscoveryReceiver = object : BroadcastReceiver() {
        @SuppressLint("MissingPermission")
        override fun onReceive(ctx: Context?, intent: Intent?) {
            when (intent?.action) {
                BluetoothDevice.ACTION_FOUND -> {
                    val device: BluetoothDevice? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
                    } else {
                        @Suppress("DEPRECATION")
                        intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
                    }
                    val rssi = intent.getShortExtra(BluetoothDevice.EXTRA_RSSI, Short.MIN_VALUE).toInt()
                    if (device != null && hasBtConnectPermission()) {
                        addOrUpdateDevice(
                            DiscoveredBtDevice(
                                name = device.name ?: "Unknown BT Device",
                                address = device.address,
                                rssi = if (rssi == Short.MIN_VALUE.toInt()) null else rssi,
                                isPaired = device.bondState == BluetoothDevice.BOND_BONDED,
                                isBle = false,
                                isLikelyJile = isLikelyJileName(device.name)
                            )
                        )
                    }
                }
                BluetoothAdapter.ACTION_DISCOVERY_FINISHED -> {
                    _uiState.value = _uiState.value.copy(isScanning = false)
                }
            }
        }
    }

    private val bleScanCallback = object : ScanCallback() {
        @SuppressLint("MissingPermission")
        override fun onScanResult(callbackType: Int, result: ScanResult?) {
            val device = result?.device ?: return
            if (!hasBtConnectPermission()) return
            val name = device.name ?: result.scanRecord?.deviceName ?: "BLE Audio Device"
            addOrUpdateDevice(
                DiscoveredBtDevice(
                    name = name,
                    address = device.address,
                    rssi = result.rssi,
                    isPaired = device.bondState == BluetoothDevice.BOND_BONDED,
                    isBle = true,
                    isLikelyJile = isLikelyJileName(name)
                )
            )
        }
    }

    init {
        refreshStatus()
    }

    fun refreshStatus() {
        val hasPerm = hasRequiredPermissions()
        val enabled = btAdapter?.isEnabled == true
        _uiState.value = _uiState.value.copy(
            hasPermissions = hasPerm,
            isBluetoothEnabled = enabled
        )
        if (hasPerm && enabled) {
            loadPairedDevices()
        }
    }

    fun hasRequiredPermissions(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(context, android.Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED &&
                ContextCompat.checkSelfPermission(context, android.Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(context, android.Manifest.permission.BLUETOOTH) == PackageManager.PERMISSION_GRANTED
        }
    }

    private fun hasBtConnectPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(context, android.Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
        } else true
    }

    private fun hasBtScanPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(context, android.Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED
        } else true
    }

    @SuppressLint("MissingPermission")
    fun loadPairedDevices() {
        val adapter = btAdapter
        if (!hasBtConnectPermission() || adapter == null) return
        val paired = adapter.bondedDevices.orEmpty().map { dev ->
            val name = dev.name ?: "Paired Device"
            DiscoveredBtDevice(
                name = name,
                address = dev.address,
                isPaired = true,
                isBle = dev.type == BluetoothDevice.DEVICE_TYPE_LE,
                isLikelyJile = isLikelyJileName(name)
            )
        }
        val merged = (_uiState.value.devices + paired)
            .distinctBy { it.address }
            .sortedWith(compareByDescending<DiscoveredBtDevice> { it.isLikelyJile }.thenByDescending { it.isPaired })
        _uiState.value = _uiState.value.copy(devices = merged)
    }

    @SuppressLint("MissingPermission")
    fun startScan() {
        refreshStatus()
        val adapter = btAdapter
        if (adapter == null) {
            appendLog("SYS", "อุปกรณ์นี้ไม่รองรับ Bluetooth Adapter")
            _uiState.value = _uiState.value.copy(lastError = "ไม่พบฮาร์ดแวร์ Bluetooth บนอุปกรณ์นี้")
            return
        }
        if (!hasRequiredPermissions()) {
            _uiState.value = _uiState.value.copy(lastError = "กรุณาอนุญาตสิทธิ์ Bluetooth ก่อนสแกน")
            return
        }
        if (!adapter.isEnabled) {
            _uiState.value = _uiState.value.copy(lastError = "กรุณาเปิด Bluetooth ในการตั้งค่าเครื่อง")
            return
        }

        loadPairedDevices()
        _uiState.value = _uiState.value.copy(
            isScanning = true,
            connectionState = if (_uiState.value.connectionState == BtConnectionState.CONNECTED) {
                BtConnectionState.CONNECTED
            } else {
                BtConnectionState.SCANNING
            },
            lastError = null
        )
        appendLog("SYS", "เริ่มสแกนหา Jile DSP (Classic SPP & BLE)...")

        if (!discoveryRegistered) {
            val filter = IntentFilter().apply {
                addAction(BluetoothDevice.ACTION_FOUND)
                addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED)
            }
            ContextCompat.registerReceiver(context, classicDiscoveryReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
            discoveryRegistered = true
        }

        if (hasBtScanPermission()) {
            runCatching {
                if (adapter.isDiscovering) adapter.cancelDiscovery()
                adapter.startDiscovery()
            }
            runCatching {
                adapter.bluetoothLeScanner?.startScan(bleScanCallback)
            }
        }

        scope.launch {
            delay(10_000)
            stopScan()
        }
    }

    @SuppressLint("MissingPermission")
    fun stopScan() {
        val adapter = btAdapter
        if (hasBtScanPermission() && adapter != null) {
            runCatching { if (adapter.isDiscovering) adapter.cancelDiscovery() }
            runCatching { adapter.bluetoothLeScanner?.stopScan(bleScanCallback) }
        }
        _uiState.value = _uiState.value.copy(
            isScanning = false,
            connectionState = if (_uiState.value.connectionState == BtConnectionState.SCANNING) {
                BtConnectionState.DISCONNECTED
            } else {
                _uiState.value.connectionState
            }
        )
    }

    @SuppressLint("MissingPermission")
    fun connectDevice(device: DiscoveredBtDevice) {
        stopScan()
        val adapter = btAdapter
        if (!hasBtConnectPermission() || adapter == null) return

        _uiState.value = _uiState.value.copy(
            connectionState = BtConnectionState.CONNECTING,
            lastError = null
        )
        appendLog("SYS", "กำลังเชื่อมต่อ ${device.name} (${device.address})...")

        val remote = runCatching { adapter.getRemoteDevice(device.address) }.getOrNull()
        if (remote == null) {
            _uiState.value = _uiState.value.copy(
                connectionState = BtConnectionState.ERROR,
                lastError = "ไม่พบที่อยู่ MAC Bluetooth"
            )
            return
        }

        if (device.isBle) {
            connectBleGatt(remote, device.name)
        } else {
            connectClassicSpp(remote, device.name)
        }
    }

    @SuppressLint("MissingPermission")
    private fun connectClassicSpp(device: BluetoothDevice, label: String) {
        scope.launch {
            try {
                disconnectInternal()
                val socket = device.createRfcommSocketToServiceRecord(SPP_UUID)
                socket.connect()
                sppSocket = socket
                sppOut = socket.outputStream
                sppIn = socket.inputStream

                _uiState.value = _uiState.value.copy(
                    connectionState = BtConnectionState.CONNECTED,
                    transportType = BtTransportType.CLASSIC_SPP,
                    connectedDeviceName = label,
                    connectedDeviceAddress = device.address,
                    lastError = null
                )
                appendLog("SYS", "เชื่อมต่อ Classic SPP สำเร็จ: $label")
                sendPacket(JileProtocol.handshakePacket(), "Handshake JILE")

                // Start RX listener
                val buf = ByteArray(256)
                while (sppSocket?.isConnected == true) {
                    val read = sppIn?.read(buf) ?: -1
                    if (read > 0) {
                        val rx = buf.copyOf(read)
                        _uiState.value = _uiState.value.copy(rxPacketCount = _uiState.value.rxPacketCount + 1)
                        appendLog("RX", JileProtocol.toHex(rx))
                    } else if (read < 0) break
                }
            } catch (e: IOException) {
                appendLog("SYS", "SPP เชื่อมต่อล้มเหลว: ${e.message}")
                _uiState.value = _uiState.value.copy(
                    connectionState = BtConnectionState.ERROR,
                    lastError = "ไม่สามารถเปิดช่องสัญญาณ SPP กับ $label ได้ (${e.localizedMessage})"
                )
                disconnectInternal()
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun connectBleGatt(device: BluetoothDevice, label: String) {
        disconnectInternal()
        bleGatt = device.connectGatt(context, false, object : BluetoothGattCallback() {
            override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
                if (newState == BluetoothProfile.STATE_CONNECTED) {
                    appendLog("SYS", "BLE เชื่อมต่อแล้ว กำลังค้นหา Service...")
                    gatt.discoverServices()
                } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                    appendLog("SYS", "BLE ตัดการเชื่อมต่อ (status=$status)")
                    _uiState.value = _uiState.value.copy(
                        connectionState = BtConnectionState.DISCONNECTED,
                        connectedDeviceName = null,
                        connectedDeviceAddress = null
                    )
                }
            }

            override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
                if (status != BluetoothGatt.GATT_SUCCESS) return
                val writable = gatt.services.flatMap { it.characteristics }.firstOrNull { ch ->
                    ch.uuid in KNOWN_WRITE_CHAR_UUIDS ||
                        (ch.properties and BluetoothGattCharacteristic.PROPERTY_WRITE) != 0 ||
                        (ch.properties and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE) != 0
                }
                if (writable != null) {
                    bleWriteChar = writable
                    _uiState.value = _uiState.value.copy(
                        connectionState = BtConnectionState.CONNECTED,
                        transportType = BtTransportType.BLE_GATT,
                        connectedDeviceName = label,
                        connectedDeviceAddress = device.address,
                        lastError = null
                    )
                    appendLog("SYS", "พบช่องเขียน BLE GATT (${writable.uuid}) พร้อมซิงค์ Jile DSP")
                    sendPacket(JileProtocol.handshakePacket(), "Handshake JILE BLE")
                } else {
                    appendLog("SYS", "ไม่พบ Writable GATT Characteristic")
                    _uiState.value = _uiState.value.copy(
                        connectionState = BtConnectionState.ERROR,
                        lastError = "อุปกรณ์ BLE นี้ไม่มีช่องรับข้อมูล DSP UART"
                    )
                }
            }

            @Deprecated("Used for compatibility below API 33")
            override fun onCharacteristicChanged(gatt: BluetoothGatt, characteristic: BluetoothGattCharacteristic) {
                val data = characteristic.value ?: return
                _uiState.value = _uiState.value.copy(rxPacketCount = _uiState.value.rxPacketCount + 1)
                appendLog("RX", JileProtocol.toHex(data))
            }
        })
    }

    /**
     * Enables explicit Loopback Protocol Test Mode when physical Jile DSP hardware is unavailable
     * (e.g., testing packet frames in the studio or emulator).
     */
    fun startLoopbackTestMode() {
        disconnectInternal()
        _uiState.value = _uiState.value.copy(
            connectionState = BtConnectionState.CONNECTED,
            transportType = BtTransportType.LOOPBACK_TEST,
            connectedDeviceName = "Jile DSP Protocol Loopback (Test)",
            connectedDeviceAddress = "LOCAL:LOOPBACK",
            lastError = null
        )
        appendLog("SYS", "เปิดโหมดทดสอบโปรโตคอล Jile DSP Loopback (สำหรับทดสอบแพ็กเก็ต)")
        sendPacket(JileProtocol.handshakePacket(), "Handshake Loopback")
    }

    fun disconnect() {
        disconnectInternal()
        _uiState.value = _uiState.value.copy(
            connectionState = BtConnectionState.DISCONNECTED,
            connectedDeviceName = null,
            connectedDeviceAddress = null
        )
        appendLog("SYS", "ตัดการเชื่อมต่อ Jile DSP แล้ว")
    }

    fun setAutoSync(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(autoSyncOnTune = enabled)
    }

    fun sendFullSync(config: DspConfiguration) {
        if (_uiState.value.connectionState != BtConnectionState.CONNECTED) return
        scope.launch {
            val packets = JileProtocol.buildFullSyncPackets(config)
            appendLog("SYS", "ส่งข้อมูลจูนทั้งหมด (${packets.size} แพ็กเก็ต) ไปยัง Jile DSP...")
            packets.forEach { pkt ->
                sendPacketInternal(pkt, null)
                delay(8)
            }
            appendLog("SYS", "ซิงค์ค่าทั้งหมดเสร็จสมบูรณ์")
        }
    }

    fun sendPacket(packet: ByteArray, label: String? = null) {
        if (_uiState.value.connectionState != BtConnectionState.CONNECTED) return
        scope.launch {
            sendPacketInternal(packet, label)
        }
    }

    @SuppressLint("MissingPermission")
    private fun sendPacketInternal(packet: ByteArray, label: String?) {
        when (_uiState.value.transportType) {
            BtTransportType.CLASSIC_SPP -> {
                runCatching {
                    sppOut?.write(packet)
                    sppOut?.flush()
                }.onFailure { err ->
                    appendLog("SYS", "ส่งข้อมูล SPP ผิดพลาด: ${err.message}")
                    disconnect()
                    return
                }
            }
            BtTransportType.BLE_GATT -> {
                val gatt = bleGatt
                val ch = bleWriteChar
                if (gatt != null && ch != null && hasBtConnectPermission()) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        gatt.writeCharacteristic(ch, packet, BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE)
                    } else {
                        @Suppress("DEPRECATION")
                        ch.value = packet
                        @Suppress("DEPRECATION")
                        gatt.writeCharacteristic(ch)
                    }
                }
            }
            BtTransportType.LOOPBACK_TEST -> {
                val valid = JileProtocol.verifyPacket(packet)
                if (valid) {
                    val ack = JileProtocol.buildPacket(packet[3], packet[4].toInt() and 0xFF, byteArrayOf(0x00))
                    _uiState.value = _uiState.value.copy(rxPacketCount = _uiState.value.rxPacketCount + 1)
                    appendLog("RX", "ACK OK (${JileProtocol.toHex(ack)})")
                }
            }
        }
        _uiState.value = _uiState.value.copy(txPacketCount = _uiState.value.txPacketCount + 1)
        val prefix = if (label != null) "[$label] " else ""
        appendLog("TX", "$prefix${JileProtocol.toHex(packet)}")
    }

    private fun addOrUpdateDevice(dev: DiscoveredBtDevice) {
        val current = _uiState.value.devices.filterNot { it.address == dev.address } + dev
        val sorted = current.sortedWith(
            compareByDescending<DiscoveredBtDevice> { it.isLikelyJile }
                .thenByDescending { it.isPaired }
                .thenBy { it.name }
        )
        _uiState.value = _uiState.value.copy(devices = sorted)
    }

    private fun isLikelyJileName(name: String?): Boolean {
        if (name.isNullOrBlank()) return false
        val upper = name.uppercase(Locale.US)
        return "JILE" in upper || "DSP" in upper || "CAR AUDIO" in upper || "A/D/S" in upper
    }

    private fun appendLog(dir: String, msg: String) {
        val entry = BtLogEntry(timeFmt.format(Date()), dir, msg)
        val next = (listOf(entry) + _uiState.value.logs).take(60)
        _uiState.value = _uiState.value.copy(logs = next)
    }

    @SuppressLint("MissingPermission")
    private fun disconnectInternal() {
        runCatching { sppSocket?.close() }
        sppSocket = null
        sppOut = null
        sppIn = null
        if (hasBtConnectPermission()) {
            runCatching { bleGatt?.disconnect(); bleGatt?.close() }
        }
        bleGatt = null
        bleWriteChar = null
    }

    fun release() {
        stopScan()
        disconnectInternal()
        if (discoveryRegistered) {
            runCatching { context.unregisterReceiver(classicDiscoveryReceiver) }
            discoveryRegistered = false
        }
    }
}
