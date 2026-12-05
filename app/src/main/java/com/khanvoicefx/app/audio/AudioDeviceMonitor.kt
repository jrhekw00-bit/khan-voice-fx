package com.khanvoicefx.app.audio

import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class AudioRouteType {
    SPEAKER,
    WIRED_HEADPHONES,
    USB_AUDIO,
    BLUETOOTH
}

data class AudioRouteInfo(
    val routeType: AudioRouteType = AudioRouteType.SPEAKER,
    val deviceLabel: String = "Phone Speaker",
    val hasHeadphones: Boolean = false,
    val preferredSampleRate: Int = 48000
)

/**
 * Tracks active audio output devices (wired 3.5mm jack, USB-C DAC/headset, Bluetooth)
 * and queries hardware native sample rate for lowest-latency Oboe configuration.
 */
class AudioDeviceMonitor(context: Context) {

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val mainHandler = Handler(Looper.getMainLooper())

    private val _routeInfo = MutableStateFlow(readCurrentRoute())
    val routeInfo: StateFlow<AudioRouteInfo> = _routeInfo.asStateFlow()

    private val callback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
            _routeInfo.value = readCurrentRoute()
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
            _routeInfo.value = readCurrentRoute()
        }
    }

    fun start() {
        _routeInfo.value = readCurrentRoute()
        audioManager.registerAudioDeviceCallback(callback, mainHandler)
    }

    fun stop() {
        audioManager.unregisterAudioDeviceCallback(callback)
    }

    private fun readCurrentRoute(): AudioRouteInfo {
        val sampleRate = audioManager.getProperty(AudioManager.PROPERTY_OUTPUT_SAMPLE_RATE)
            ?.toIntOrNull()
            ?.takeIf { it in 8000..192000 }
            ?: 48000

        val outputs = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)

        val wired = outputs.firstOrNull {
            it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES
        }
        if (wired != null) {
            return AudioRouteInfo(
                routeType = AudioRouteType.WIRED_HEADPHONES,
                deviceLabel = wired.productName?.toString()?.takeIf { it.isNotBlank() } ?: "Wired Headphones",
                hasHeadphones = true,
                preferredSampleRate = sampleRate
            )
        }

        val usb = outputs.firstOrNull {
            it.type == AudioDeviceInfo.TYPE_USB_HEADSET ||
                it.type == AudioDeviceInfo.TYPE_USB_DEVICE
        }
        if (usb != null) {
            return AudioRouteInfo(
                routeType = AudioRouteType.USB_AUDIO,
                deviceLabel = usb.productName?.toString()?.takeIf { it.isNotBlank() } ?: "USB Audio",
                hasHeadphones = true,
                preferredSampleRate = sampleRate
            )
        }

        val bt = outputs.firstOrNull { device ->
            val isBleHeadset = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                device.type == AudioDeviceInfo.TYPE_BLE_HEADSET
            device.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                device.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                isBleHeadset
        }
        if (bt != null) {
            return AudioRouteInfo(
                routeType = AudioRouteType.BLUETOOTH,
                deviceLabel = bt.productName?.toString()?.takeIf { it.isNotBlank() } ?: "Bluetooth Audio",
                hasHeadphones = true,
                preferredSampleRate = sampleRate
            )
        }

        return AudioRouteInfo(
            routeType = AudioRouteType.SPEAKER,
            deviceLabel = "Phone Speaker",
            hasHeadphones = false,
            preferredSampleRate = sampleRate
        )
    }
}
