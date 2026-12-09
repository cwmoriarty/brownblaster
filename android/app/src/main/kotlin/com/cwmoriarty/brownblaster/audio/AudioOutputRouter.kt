package com.cwmoriarty.brownblaster.audio

import android.content.Context
import android.content.Intent
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class OutputRouteKind {
    PHONE,
    BLUETOOTH,
    CAST;

    fun title(isTablet: Boolean): String = when (this) {
        PHONE -> if (isTablet) "Tablet" else "Phone"
        BLUETOOTH -> "Bluetooth"
        CAST -> "Cast"
    }
}

data class AudioRouteState(
    val activeRoute: OutputRouteKind = OutputRouteKind.PHONE,
    val activeDeviceName: String = "Phone Speaker",
    val isTablet: Boolean = false,
)

class AudioOutputRouter(
    context: Context,
    val castProvider: GoogleCastProvider,
) {
    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val isTablet = appContext.resources.configuration.smallestScreenWidthDp >= 600

    private val _routeState = MutableStateFlow(
        AudioRouteState(
            activeRoute = OutputRouteKind.PHONE,
            activeDeviceName = if (isTablet) "Tablet Speaker" else "Phone Speaker",
            isTablet = isTablet,
        ),
    )
    val routeState: StateFlow<AudioRouteState> = _routeState.asStateFlow()

    val availableRoutes: List<OutputRouteKind>
        get() = listOf(OutputRouteKind.PHONE, OutputRouteKind.BLUETOOTH, OutputRouteKind.CAST)

    private val deviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) {
            refreshRoute()
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>) {
            refreshRoute()
        }
    }

    init {
        audioManager.registerAudioDeviceCallback(deviceCallback, Handler(Looper.getMainLooper()))
        refreshRoute()
    }

    fun refreshRoute() {
        val cast = castProvider.state.value
        if (cast.isConnected) {
            _routeState.value = AudioRouteState(
                activeRoute = OutputRouteKind.CAST,
                activeDeviceName = cast.connectedDeviceName ?: "Google Cast",
                isTablet = isTablet,
            )
            return
        }

        val outputs = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        val bluetoothDevice = outputs.firstOrNull { device ->
            device.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                device.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                    (device.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                        device.type == AudioDeviceInfo.TYPE_BLE_SPEAKER))
        }

        if (bluetoothDevice != null) {
            val name = bluetoothDevice.productName?.toString()?.takeIf { it.isNotBlank() } ?: "Bluetooth Audio"
            _routeState.value = AudioRouteState(
                activeRoute = OutputRouteKind.BLUETOOTH,
                activeDeviceName = name,
                isTablet = isTablet,
            )
            return
        }

        val wiredOrUsb = outputs.firstOrNull { device ->
            device.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                device.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                device.type == AudioDeviceInfo.TYPE_USB_HEADSET ||
                device.type == AudioDeviceInfo.TYPE_USB_DEVICE
        }
        if (wiredOrUsb != null) {
            val name = wiredOrUsb.productName?.toString()?.takeIf { it.isNotBlank() } ?: "Headphones"
            _routeState.value = AudioRouteState(
                activeRoute = OutputRouteKind.PHONE,
                activeDeviceName = name,
                isTablet = isTablet,
            )
            return
        }

        _routeState.value = AudioRouteState(
            activeRoute = OutputRouteKind.PHONE,
            activeDeviceName = if (isTablet) "Tablet Speaker" else "Phone Speaker",
            isTablet = isTablet,
        )
    }

    /**
     * Opens Android's system media output switcher when available, falling back to Bluetooth settings.
     */
    fun openSystemAudioOutputPicker(context: Context) {
        val candidates = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                add(
                    Intent("com.android.systemui.action.LAUNCH_MEDIA_OUTPUT_DIALOG").apply {
                        putExtra("package_name", context.packageName)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    },
                )
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(
                    Intent(Settings.Panel.ACTION_VOLUME).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    },
                )
            }
            add(
                Intent(Settings.ACTION_BLUETOOTH_SETTINGS).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                },
            )
        }

        for (intent in candidates) {
            val started = runCatching {
                context.startActivity(intent)
                true
            }.getOrDefault(false)
            if (started) return
        }
    }
}
