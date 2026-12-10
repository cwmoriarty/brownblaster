package com.cwmoriarty.brownblaster.audio

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.pm.PackageManager
import android.media.midi.MidiDevice
import android.media.midi.MidiDeviceInfo
import android.media.midi.MidiManager
import android.media.midi.MidiOutputPort
import android.media.midi.MidiReceiver
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.ParcelUuid
import android.util.Log
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

data class DiscoveredBleMidiDevice(
    val address: String,
    val name: String,
    val bluetoothDevice: BluetoothDevice,
)

data class KerfMidiUiState(
    val connectedDevices: List<String> = emptyList(),
    val discoveredBleDevices: List<DiscoveredBleMidiDevice> = emptyList(),
    val isScanning: Boolean = false,
    val lastEventSummary: String = "Listening for Bluetooth or USB MIDI",
    val learningTarget: KerfMidiTarget? = null,
    val ccAssignments: Map<KerfMidiTarget, Int> = KerfMidiTarget.entries.associateWith { it.defaultCC },
) {
    val isConnected: Boolean get() = connectedDevices.isNotEmpty()
}

/**
 * Handles Android Bluetooth LE MIDI + USB MIDI via `android.media.midi.MidiManager` and
 * `BluetoothLeScanner` (MMA BLE MIDI UUID 03B80E5A-EDE8-4B33-A751-6CE34EC4C700).
 */
class KerfMidiManager(
    context: Context,
    private val kerfDsp: KerfDsp,
) {
    companion object {
        private const val TAG = "KerfMidiManager"
        private const val PREFS_NAME = "brownblaster_midi_prefs"
        private const val KEY_CC_PREFIX = "cc_"
        private val BLE_MIDI_SERVICE_UUID = UUID.fromString("03B80E5A-EDE8-4B33-A751-6CE34EC4C700")
    }

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val midiManager = appContext.getSystemService(Context.MIDI_SERVICE) as? MidiManager
    private val bluetoothManager = appContext.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val mainHandler = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _state = MutableStateFlow(
        KerfMidiUiState(ccAssignments = loadCCAssignments()),
    )
    val state: StateFlow<KerfMidiUiState> = _state.asStateFlow()

    var onNoteActivity: (() -> Unit)? = null
    var onControlChange: ((KerfMidiTarget, Float) -> Unit)? = null
    var onProgramChange: ((Int) -> Unit)? = null

    private val openDevices = mutableMapOf<Int, Pair<MidiDevice, List<MidiOutputPort>>>()
    private val connectedNames = linkedMapOf<Int, String>()
    private val bleDiscovered = linkedMapOf<String, DiscoveredBleMidiDevice>()
    private var started = false
    private var scanCallback: ScanCallback? = null

    private val deviceCallback = object : MidiManager.DeviceCallback() {
        override fun onDeviceAdded(device: MidiDeviceInfo) {
            if (device.outputPortCount > 0) {
                openMidiDeviceInfo(device)
            }
        }

        override fun onDeviceRemoved(device: MidiDeviceInfo) {
            closeDeviceId(device.id)
        }
    }

    fun startIfNeeded() {
        val mm = midiManager ?: run {
            _state.update { it.copy(lastEventSummary = "MIDI service unavailable on this device") }
            return
        }
        if (!started) {
            started = true
            mm.registerDeviceCallback(deviceCallback, mainHandler)
        }
        refreshMidiDevices()
    }

    @Suppress("DEPRECATION")
    fun refreshMidiDevices() {
        val mm = midiManager ?: return
        val infos: List<MidiDeviceInfo> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            mm.getDevicesForTransport(MidiManager.TRANSPORT_MIDI_BYTE_STREAM).toList()
        } else {
            mm.devices.toList()
        }
        for (info in infos) {
            if (info.outputPortCount > 0 && !openDevices.containsKey(info.id)) {
                openMidiDeviceInfo(info)
            }
        }
        publishConnectedDevices()
    }

    fun hasBleScanPermissions(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(appContext, Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED &&
                ContextCompat.checkSelfPermission(appContext, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(appContext, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        }
    }

    @SuppressLint("MissingPermission")
    fun startBleScan() {
        startIfNeeded()
        if (!hasBleScanPermissions()) {
            _state.update { it.copy(lastEventSummary = "Grant Bluetooth permission to scan BLE MIDI") }
            return
        }
        val adapter = bluetoothManager?.adapter
        val scanner = adapter?.bluetoothLeScanner
        if (adapter == null || !adapter.isEnabled || scanner == null) {
            _state.update { it.copy(isScanning = false, lastEventSummary = "Turn on Bluetooth to scan for MIDI devices") }
            return
        }
        stopBleScan()
        bleDiscovered.clear()

        val cb = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                val dev = result.device ?: return
                val addr = dev.address ?: return
                val devName = runCatching { dev.name }.getOrNull()?.takeIf { it.isNotBlank() }
                    ?: result.scanRecord?.deviceName?.takeIf { it.isNotBlank() }
                    ?: "Bluetooth MIDI ($addr)"
                bleDiscovered[addr] = DiscoveredBleMidiDevice(addr, devName, dev)
                _state.update { it.copy(discoveredBleDevices = bleDiscovered.values.toList()) }
            }

            override fun onScanFailed(errorCode: Int) {
                _state.update { it.copy(isScanning = false, lastEventSummary = "BLE MIDI scan failed ($errorCode)") }
            }
        }
        scanCallback = cb

        val filter = ScanFilter.Builder()
            .setServiceUuid(ParcelUuid(BLE_MIDI_SERVICE_UUID))
            .build()
        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()

        runCatching {
            scanner.startScan(listOf(filter), settings, cb)
            _state.update {
                it.copy(
                    isScanning = true,
                    discoveredBleDevices = emptyList(),
                    lastEventSummary = "Scanning for Bluetooth MIDI controllers...",
                )
            }
            mainHandler.postDelayed({ stopBleScan() }, 12_000L)
        }.onFailure { t ->
            Log.w(TAG, "BLE scan failed", t)
            _state.update { it.copy(isScanning = false, lastEventSummary = "BLE MIDI scan unavailable") }
        }
    }

    @SuppressLint("MissingPermission")
    fun stopBleScan() {
        val cb = scanCallback ?: return
        scanCallback = null
        if (hasBleScanPermissions()) {
            runCatching { bluetoothManager?.adapter?.bluetoothLeScanner?.stopScan(cb) }
        }
        _state.update { it.copy(isScanning = false) }
    }

    @SuppressLint("MissingPermission")
    fun connectBleMidiDevice(device: DiscoveredBleMidiDevice) {
        val mm = midiManager ?: return
        stopBleScan()
        _state.update { it.copy(lastEventSummary = "Connecting to ${device.name}...") }
        mm.openBluetoothDevice(
            device.bluetoothDevice,
            { opened ->
                if (opened == null) {
                    _state.update { it.copy(lastEventSummary = "Could not connect to ${device.name}") }
                } else {
                    attachOpenedDevice(opened, fallbackName = device.name)
                }
            },
            mainHandler,
        )
    }

    fun ccNumber(target: KerfMidiTarget): Int =
        _state.value.ccAssignments[target] ?: target.defaultCC

    fun beginLearn(target: KerfMidiTarget) {
        _state.update { cur ->
            cur.copy(learningTarget = if (cur.learningTarget == target) null else target)
        }
    }

    fun clearLearn() {
        _state.update { it.copy(learningTarget = null) }
    }

    fun resetCCDefaults() {
        val defaults = KerfMidiTarget.entries.associateWith { it.defaultCC }
        saveCCAssignments(defaults)
        _state.update {
            it.copy(
                learningTarget = null,
                ccAssignments = defaults,
                lastEventSummary = "MIDI CC map reset to defaults",
            )
        }
    }

    private fun openMidiDeviceInfo(info: MidiDeviceInfo) {
        val mm = midiManager ?: return
        val name = info.properties.getString(MidiDeviceInfo.PROPERTY_NAME)
            ?: info.properties.getString(MidiDeviceInfo.PROPERTY_PRODUCT)
            ?: "MIDI Device"
        mm.openDevice(
            info,
            { opened ->
                if (opened != null) {
                    attachOpenedDevice(opened, fallbackName = name)
                }
            },
            mainHandler,
        )
    }

    private fun attachOpenedDevice(device: MidiDevice, fallbackName: String) {
        val info = device.info
        val id = info.id
        closeDeviceId(id)

        val ports = mutableListOf<MidiOutputPort>()
        for (portIdx in 0 until info.outputPortCount) {
            val port = device.openOutputPort(portIdx) ?: continue
            port.connect(KerfByteStreamReceiver())
            ports.add(port)
        }
        if (ports.isEmpty()) {
            runCatching { device.close() }
            return
        }
        val name = info.properties.getString(MidiDeviceInfo.PROPERTY_NAME)
            ?.takeIf { it.isNotBlank() }
            ?: fallbackName
        openDevices[id] = device to ports
        connectedNames[id] = name
        publishConnectedDevices()
        _state.update { it.copy(lastEventSummary = "Connected to $name") }
    }

    private fun closeDeviceId(id: Int) {
        val pair = openDevices.remove(id)
        connectedNames.remove(id)
        if (pair != null) {
            pair.second.forEach { runCatching { it.close() } }
            runCatching { pair.first.close() }
        }
        publishConnectedDevices()
    }

    private fun publishConnectedDevices() {
        val list = connectedNames.values.toList()
        _state.update { cur ->
            val summary = if (list.isEmpty() && cur.lastEventSummary.startsWith("Connected")) {
                "No Bluetooth MIDI devices connected"
            } else {
                cur.lastEventSummary
            }
            cur.copy(connectedDevices = list, lastEventSummary = summary)
        }
    }

    private inner class KerfByteStreamReceiver : MidiReceiver() {
        private var runningStatus = 0
        private var dataByte1 = -1

        override fun onSend(msg: ByteArray, offset: Int, count: Int, timestamp: Long) {
            val end = minOf(msg.size, offset + count)
            for (i in offset until end) {
                val b = msg[i].toInt() and 0xFF
                if (b >= 0xF8) continue // realtime clock bytes do not alter running status
                if (b >= 0x80) {
                    runningStatus = if (b < 0xF0) b else 0
                    dataByte1 = -1
                    continue
                }
                val cmd = runningStatus and 0xF0
                when (cmd) {
                    0xC0 -> { // Program Change (1 data byte)
                        val program = b and 0x7F
                        scope.launch { handleProgramChange(program) }
                    }
                    0xD0 -> Unit // Channel pressure (1 data byte, ignored)
                    0x80, 0x90, 0xB0, 0xE0 -> { // 2-byte channel messages
                        if (dataByte1 < 0) {
                            dataByte1 = b and 0x7F
                        } else {
                            val d1 = dataByte1
                            val d2 = b and 0x7F
                            dataByte1 = -1
                            dispatchChannelMessage(cmd, d1, d2)
                        }
                    }
                }
            }
        }
    }

    private fun dispatchChannelMessage(cmd: Int, d1: Int, d2: Int) {
        when (cmd) {
            0x90 -> {
                if (d2 > 0) {
                    kerfDsp.enqueueMidiNoteOn(midi = d1, velocity = d2 / 127f, sustain = true)
                    scope.launch {
                        _state.update { it.copy(lastEventSummary = "Note ${midiNoteName(d1)} · vel $d2") }
                        onNoteActivity?.invoke()
                    }
                } else {
                    kerfDsp.enqueueMidiNoteOff(midi = d1)
                }
            }
            0x80 -> kerfDsp.enqueueMidiNoteOff(midi = d1)
            0xE0 -> {
                val raw14 = (d2 shl 7) or d1
                val norm = (raw14 - 8192f) / 8192f
                kerfDsp.setPitchBend(norm * 2f)
            }
            0xB0 -> {
                val norm = d2 / 127f
                scope.launch { handleControlChange(cc = d1, value = norm, rawValue = d2) }
            }
        }
    }

    private fun handleControlChange(cc: Int, value: Float, rawValue: Int) {
        val st = _state.value
        val learning = st.learningTarget
        if (learning != null) {
            val updated = st.ccAssignments.toMutableMap()
            updated[learning] = cc
            saveCCAssignments(updated)
            _state.update {
                it.copy(
                    learningTarget = null,
                    ccAssignments = updated,
                    lastEventSummary = "Mapped CC $cc -> ${learning.displayName}",
                )
            }
            onControlChange?.invoke(learning, value)
            return
        }

        var matched = false
        for (target in KerfMidiTarget.entries) {
            if ((st.ccAssignments[target] ?: target.defaultCC) == cc) {
                matched = true
                onControlChange?.invoke(target, value)
                _state.update { it.copy(lastEventSummary = "CC $cc ($rawValue) -> ${target.displayName}") }
            }
        }
        if (!matched && cc == 73) {
            onControlChange?.invoke(KerfMidiTarget.DRIFT, value)
            _state.update { it.copy(lastEventSummary = "CC 73 ($rawValue) -> Drift") }
        } else if (!matched) {
            _state.update { it.copy(lastEventSummary = "CC $cc · $rawValue (tap Learn to map)") }
        }
    }

    private fun handleProgramChange(program: Int) {
        _state.update { it.copy(lastEventSummary = "Program ${program + 1}") }
        onProgramChange?.invoke(program)
    }

    private fun midiNoteName(midi: Int): String {
        val names = arrayOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")
        val c = midi.coerceIn(0, 127)
        return "${names[c % 12]}${(c / 12) - 1}"
    }

    private fun loadCCAssignments(): Map<KerfMidiTarget, Int> {
        val map = mutableMapOf<KerfMidiTarget, Int>()
        for (t in KerfMidiTarget.entries) {
            val saved = prefs.getInt(KEY_CC_PREFIX + t.name, t.defaultCC)
            map[t] = saved.coerceIn(0, 127)
        }
        return map
    }

    private fun saveCCAssignments(map: Map<KerfMidiTarget, Int>) {
        val editor = prefs.edit()
        for ((k, v) in map) {
            editor.putInt(KEY_CC_PREFIX + k.name, v)
        }
        editor.apply()
    }
}
