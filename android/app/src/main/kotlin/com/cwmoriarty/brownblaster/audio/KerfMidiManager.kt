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
import android.media.midi.MidiInputPort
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
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit

data class DiscoveredBleMidiDevice(
    val address: String,
    val name: String,
    val bluetoothDevice: BluetoothDevice,
)

data class KerfMidiUiState(
    val connectedDevices: List<String> = emptyList(),
    val connectedOutputs: List<String> = emptyList(),
    val discoveredBleDevices: List<DiscoveredBleMidiDevice> = emptyList(),
    val isScanning: Boolean = false,
    val lastEventSummary: String = "Listening for Bluetooth or USB MIDI",
    val learningTarget: KerfMidiTarget? = null,
    val ccAssignments: Map<KerfMidiTarget, Int> = KerfMidiTarget.entries.associateWith { it.defaultCC },
    val midiOutNotesEnabled: Boolean = true,
    val midiClockMode: KerfMidiClockMode = KerfMidiClockMode.SEND,
    val midiOutChannel: Int = 1,
    val isExternalClockLocked: Boolean = false,
) {
    val isConnected: Boolean get() = connectedDevices.isNotEmpty() || connectedOutputs.isNotEmpty()
}

/**
 * Handles Android Bluetooth LE MIDI + USB MIDI input & output via `android.media.midi.MidiManager`
 * and `BluetoothLeScanner` (MMA BLE MIDI UUID 03B80E5A-EDE8-4B33-A751-6CE34EC4C700),
 * including 24 PPQN MIDI Clock Send/Sync and sequencer/arpeggiator MIDI Out.
 */
class KerfMidiManager(
    context: Context,
    private val kerfDsp: KerfDsp,
) {
    companion object {
        private const val TAG = "KerfMidiManager"
        private const val PREFS_NAME = "brownblaster_midi_prefs"
        private const val KEY_CC_PREFIX = "cc_"
        private const val KEY_OUT_NOTES = "midi_out_notes"
        private const val KEY_CLOCK_MODE = "midi_clock_mode"
        private const val KEY_OUT_CHANNEL = "midi_out_channel"
        private val BLE_MIDI_SERVICE_UUID = UUID.fromString("03B80E5A-EDE8-4B33-A751-6CE34EC4C700")
    }

    private data class OpenMidiConnection(
        val device: MidiDevice,
        val outputPortsFromDevice: List<MidiOutputPort>, // Device -> App (MIDI IN)
        val inputPortsToDevice: List<MidiInputPort>,     // App -> Device (MIDI OUT)
        val name: String,
    )

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val midiManager = appContext.getSystemService(Context.MIDI_SERVICE) as? MidiManager
    private val bluetoothManager = appContext.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val mainHandler = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val initialOutNotes = prefs.getBoolean(KEY_OUT_NOTES, true)
    private val initialClockMode = KerfMidiClockMode.fromOrdinal(prefs.getInt(KEY_CLOCK_MODE, KerfMidiClockMode.SEND.ordinal))
    private val initialChannel = prefs.getInt(KEY_OUT_CHANNEL, 1).coerceIn(1, 16)

    private val _state = MutableStateFlow(
        KerfMidiUiState(
            ccAssignments = loadCCAssignments(),
            midiOutNotesEnabled = initialOutNotes,
            midiClockMode = initialClockMode,
            midiOutChannel = initialChannel,
        ),
    )
    val state: StateFlow<KerfMidiUiState> = _state.asStateFlow()

    var onNoteActivity: (() -> Unit)? = null
    var onControlChange: ((KerfMidiTarget, Float) -> Unit)? = null
    var onProgramChange: ((Int) -> Unit)? = null
    var onExternalClockBpm: ((Float) -> Unit)? = null
    var onExternalTransport: ((Boolean) -> Unit)? = null

    private val openDevices = mutableMapOf<Int, OpenMidiConnection>()
    private val activeOutPorts = CopyOnWriteArrayList<MidiInputPort>()
    private val bleDiscovered = linkedMapOf<String, DiscoveredBleMidiDevice>()
    private var started = false
    private var scanCallback: ScanCallback? = null

    @Volatile private var outChannelIndex = initialChannel - 1
    private val outExecutor = Executors.newSingleThreadScheduledExecutor { r ->
        Thread(r, "KerfMidiOut").apply { priority = Thread.MAX_PRIORITY; isDaemon = true }
    }
    private var outDrainTask: ScheduledFuture<*>? = null
    private val outDrainBuf = IntArray(64)
    private val msg3 = ByteArray(3)
    private val msg1 = ByteArray(1)

    // External 24 PPQN clock BPM estimator
    @Volatile private var lastClockTickNs = 0L
    @Volatile private var smoothedExtBpm = 120.0

    init {
        kerfDsp.setMidiOutNotesEnabled(initialOutNotes)
        kerfDsp.setMidiClockMode(initialClockMode)
    }

    private val deviceCallback = object : MidiManager.DeviceCallback() {
        override fun onDeviceAdded(device: MidiDeviceInfo) {
            if (device.outputPortCount > 0 || device.inputPortCount > 0) {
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
            startMidiOutLoop()
        }
        refreshMidiDevices()
    }

    private fun startMidiOutLoop() {
        if (outDrainTask != null) return
        outDrainTask = outExecutor.scheduleAtFixedRate({
            runCatching { drainAndSendMidiOut() }
        }, 0L, 2L, TimeUnit.MILLISECONDS)
    }

    private fun drainAndSendMidiOut() {
        val count = kerfDsp.drainMidiOutEvents(outDrainBuf)
        if (count <= 0) return
        if (activeOutPorts.isEmpty()) return
        val ch = outChannelIndex and 0x0F

        for (i in 0 until count) {
            val ev = outDrainBuf[i]
            val kind = (ev ushr 24) and 0x0F
            val midi = (ev ushr 8) and 0x7F
            val vel = ev and 0x7F

            when (kind) {
                KerfDsp.MIDI_OUT_KIND_NOTE_ON -> {
                    msg3[0] = (0x90 or ch).toByte()
                    msg3[1] = midi.toByte()
                    msg3[2] = vel.coerceAtLeast(1).toByte()
                    broadcastBytes(msg3, 3)
                }
                KerfDsp.MIDI_OUT_KIND_NOTE_OFF -> {
                    msg3[0] = (0x80 or ch).toByte()
                    msg3[1] = midi.toByte()
                    msg3[2] = 0
                    broadcastBytes(msg3, 3)
                }
                KerfDsp.MIDI_OUT_KIND_CLOCK -> {
                    msg1[0] = 0xF8.toByte()
                    broadcastBytes(msg1, 1)
                }
                KerfDsp.MIDI_OUT_KIND_START -> {
                    msg1[0] = 0xFA.toByte()
                    broadcastBytes(msg1, 1)
                }
                KerfDsp.MIDI_OUT_KIND_STOP -> {
                    msg1[0] = 0xFC.toByte()
                    broadcastBytes(msg1, 1)
                }
            }
        }
    }

    private fun broadcastBytes(bytes: ByteArray, length: Int) {
        val now = System.nanoTime()
        for (port in activeOutPorts) {
            runCatching { port.send(bytes, 0, length, now) }
        }
    }

    fun setMidiOutNotesEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_OUT_NOTES, enabled).apply()
        kerfDsp.setMidiOutNotesEnabled(enabled)
        _state.update { it.copy(midiOutNotesEnabled = enabled) }
        if (!enabled) {
            sendAllNotesOffAndStop(sendStop = false)
        }
    }

    fun setMidiClockMode(mode: KerfMidiClockMode) {
        prefs.edit().putInt(KEY_CLOCK_MODE, mode.ordinal).apply()
        kerfDsp.setMidiClockMode(mode)
        _state.update {
            it.copy(
                midiClockMode = mode,
                isExternalClockLocked = if (mode == KerfMidiClockMode.SYNC) it.isExternalClockLocked else false,
                lastEventSummary = mode.summary,
            )
        }
        if (mode != KerfMidiClockMode.SEND) {
            sendAllNotesOffAndStop(sendStop = true)
        }
    }

    fun setMidiOutChannel(channel: Int) {
        val clamped = channel.coerceIn(1, 16)
        outChannelIndex = clamped - 1
        prefs.edit().putInt(KEY_OUT_CHANNEL, clamped).apply()
        _state.update { it.copy(midiOutChannel = clamped) }
    }

    fun sendAllNotesOffAndStop(sendStop: Boolean = true) {
        kerfDsp.requestMidiOutFlush()
        val shouldStop = sendStop && _state.value.midiClockMode == KerfMidiClockMode.SEND
        outExecutor.execute {
            val ch = outChannelIndex and 0x0F
            val cc = byteArrayOf((0xB0 or ch).toByte(), 123, 0)
            broadcastBytes(cc, 3)
            if (shouldStop) {
                val stop = byteArrayOf(0xFC.toByte())
                broadcastBytes(stop, 1)
            }
        }
    }

    fun updateExternalClockLockState() {
        val locked = kerfDsp.isExternalClockLocked && _state.value.midiClockMode == KerfMidiClockMode.SYNC
        if (_state.value.isExternalClockLocked != locked) {
            _state.update { it.copy(isExternalClockLocked = locked) }
        }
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
            if ((info.outputPortCount > 0 || info.inputPortCount > 0) && !openDevices.containsKey(info.id)) {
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

        val inFromDevice = mutableListOf<MidiOutputPort>()
        for (portIdx in 0 until info.outputPortCount) {
            val port = device.openOutputPort(portIdx) ?: continue
            port.connect(KerfByteStreamReceiver())
            inFromDevice.add(port)
        }

        val outToDevice = mutableListOf<MidiInputPort>()
        for (portIdx in 0 until info.inputPortCount) {
            val port = device.openInputPort(portIdx) ?: continue
            outToDevice.add(port)
            activeOutPorts.add(port)
        }

        if (inFromDevice.isEmpty() && outToDevice.isEmpty()) {
            runCatching { device.close() }
            return
        }
        val name = info.properties.getString(MidiDeviceInfo.PROPERTY_NAME)
            ?.takeIf { it.isNotBlank() }
            ?: fallbackName
        openDevices[id] = OpenMidiConnection(
            device = device,
            outputPortsFromDevice = inFromDevice,
            inputPortsToDevice = outToDevice,
            name = name,
        )
        publishConnectedDevices()
        _state.update { it.copy(lastEventSummary = "Connected to $name") }
    }

    private fun closeDeviceId(id: Int) {
        val conn = openDevices.remove(id)
        if (conn != null) {
            conn.outputPortsFromDevice.forEach { runCatching { it.close() } }
            conn.inputPortsToDevice.forEach { port ->
                activeOutPorts.remove(port)
                runCatching { port.close() }
            }
            runCatching { conn.device.close() }
        }
        publishConnectedDevices()
    }

    private fun publishConnectedDevices() {
        val inNames = openDevices.values.filter { it.outputPortsFromDevice.isNotEmpty() }.map { it.name }.distinct()
        val outNames = openDevices.values.filter { it.inputPortsToDevice.isNotEmpty() }.map { it.name }.distinct()
        _state.update { cur ->
            val summary = if (inNames.isEmpty() && outNames.isEmpty() && cur.lastEventSummary.startsWith("Connected")) {
                "No Bluetooth MIDI devices connected"
            } else {
                cur.lastEventSummary
            }
            cur.copy(connectedDevices = inNames, connectedOutputs = outNames, lastEventSummary = summary)
        }
    }

    private fun handleRealtimeByte(byteVal: Int, timestampNs: Long) {
        when (byteVal) {
            0xF8 -> { // 24 PPQN Clock Tick
                val nowNs = if (timestampNs > 0L) timestampNs else System.nanoTime()
                val prev = lastClockTickNs
                lastClockTickNs = nowNs
                var measured: Float? = null
                if (prev > 0L) {
                    val dtSec = (nowNs - prev) / 1_000_000_000.0
                    if (dtSec in 0.008..0.080) {
                        val instBpm = 60.0 / (dtSec * 24.0)
                        smoothedExtBpm = smoothedExtBpm * 0.84 + instBpm * 0.16
                        measured = smoothedExtBpm.toFloat().coerceIn(56f, 184f)
                    }
                }
                kerfDsp.enqueueExternalClock(KerfDsp.EXT_CLOCK_CMD_TICK, measured)
                if (measured != null && _state.value.midiClockMode == KerfMidiClockMode.SYNC) {
                    val bpmVal = measured
                    scope.launch {
                        _state.update { it.copy(isExternalClockLocked = true) }
                        onExternalClockBpm?.invoke(bpmVal)
                    }
                }
            }
            0xFA -> { // Start
                lastClockTickNs = 0L
                kerfDsp.enqueueExternalClock(KerfDsp.EXT_CLOCK_CMD_START)
                if (_state.value.midiClockMode == KerfMidiClockMode.SYNC) {
                    scope.launch {
                        _state.update { it.copy(lastEventSummary = "External MIDI Start", isExternalClockLocked = true) }
                        onExternalTransport?.invoke(true)
                    }
                }
            }
            0xFB -> { // Continue
                kerfDsp.enqueueExternalClock(KerfDsp.EXT_CLOCK_CMD_CONTINUE)
                if (_state.value.midiClockMode == KerfMidiClockMode.SYNC) {
                    scope.launch {
                        _state.update { it.copy(lastEventSummary = "External MIDI Continue", isExternalClockLocked = true) }
                        onExternalTransport?.invoke(true)
                    }
                }
            }
            0xFC -> { // Stop
                kerfDsp.enqueueExternalClock(KerfDsp.EXT_CLOCK_CMD_STOP)
                if (_state.value.midiClockMode == KerfMidiClockMode.SYNC) {
                    scope.launch {
                        _state.update { it.copy(lastEventSummary = "External MIDI Stop") }
                        onExternalTransport?.invoke(false)
                    }
                }
            }
        }
    }

    private inner class KerfByteStreamReceiver : MidiReceiver() {
        private var runningStatus = 0
        private var dataByte1 = -1

        override fun onSend(msg: ByteArray, offset: Int, count: Int, timestamp: Long) {
            val end = minOf(msg.size, offset + count)
            for (i in offset until end) {
                val b = msg[i].toInt() and 0xFF
                if (b >= 0xF8) {
                    // System real-time messages (0xF8 Clock, 0xFA Start, 0xFB Continue, 0xFC Stop) never alter running status
                    handleRealtimeByte(b, timestamp)
                    continue
                }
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
                    kerfDsp.enqueueMidiNoteOn(midi = d1, velocity = d2 / 127f, sustain = true, fromExternalMidi = true)
                    scope.launch {
                        _state.update { it.copy(lastEventSummary = "Note ${midiNoteName(d1)} · vel $d2") }
                        onNoteActivity?.invoke()
                    }
                } else {
                    kerfDsp.enqueueMidiNoteOff(midi = d1, fromExternalMidi = true)
                }
            }
            0x80 -> kerfDsp.enqueueMidiNoteOff(midi = d1, fromExternalMidi = true)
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
