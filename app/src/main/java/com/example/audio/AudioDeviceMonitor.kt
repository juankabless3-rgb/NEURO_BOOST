package com.example.audio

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

/**
 * Monitors real Android audio output routes via [AudioManager.getDevices] and
 * [AudioDeviceCallback] without requiring Bluetooth or location permissions.
 *
 * Classifies Speaker, Headphones, Bluetooth, and External outputs cleanly.
 */
class AudioDeviceMonitor(
    context: Context,
) {
    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    private val _devices = MutableStateFlow<List<AudioOutputDevice>>(emptyList())
    val devices: StateFlow<List<AudioOutputDevice>> = _devices.asStateFlow()

    private val _activeDevice = MutableStateFlow<AudioOutputDevice?>(null)
    val activeDevice: StateFlow<AudioOutputDevice?> = _activeDevice.asStateFlow()

    private var isRegistered = false

    private val deviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
            refreshDevices()
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
            refreshDevices()
        }
    }

    fun start() {
        if (!isRegistered) {
            runCatching {
                audioManager?.registerAudioDeviceCallback(
                    deviceCallback,
                    Handler(Looper.getMainLooper()),
                )
                isRegistered = true
            }
        }
        refreshDevices()
    }

    fun stop() {
        if (!isRegistered) return
        runCatching {
            audioManager?.unregisterAudioDeviceCallback(deviceCallback)
        }
        isRegistered = false
    }

    fun refreshDevices() {
        val manager = audioManager
        if (manager == null) {
            _devices.value = emptyList()
            _activeDevice.value = null
            return
        }

        val rawOutputs = runCatching {
            manager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        }.getOrDefault(emptyArray())

        val classified = rawOutputs
            .filter { it.isSink && isUserFacingOutputType(it.type) }
            .map { info ->
                val category = classifyDeviceType(info.type)
                val productName = info.productName?.toString()?.trim().orEmpty()
                val label = if (productName.isNotEmpty() && !productName.equals(Build.MODEL, ignoreCase = true)) {
                    productName
                } else {
                    defaultLabelFor(category, info.type)
                }
                AudioOutputDevice(
                    id = info.id,
                    name = label,
                    type = category,
                    rawType = info.type,
                    isActive = false,
                )
            }
            .distinctBy { "${it.type}_${it.name}_${it.rawType}" }

        // Select the highest-priority active output route (matches typical Android media routing)
        val prioritized = classified.sortedByDescending { routePriority(it.type, it.rawType) }
        val activeId = prioritized.firstOrNull()?.id

        val finalized = prioritized.map { device ->
            device.copy(isActive = device.id == activeId)
        }

        _devices.value = finalized
        _activeDevice.value = finalized.firstOrNull { it.isActive }
    }

    companion object {
        fun classifyDeviceType(rawType: Int): AudioOutputDeviceType {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (rawType == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                    rawType == AudioDeviceInfo.TYPE_BLE_SPEAKER
                ) {
                    return AudioOutputDeviceType.BLUETOOTH
                }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                if (rawType == AudioDeviceInfo.TYPE_BLE_BROADCAST) {
                    return AudioOutputDeviceType.BLUETOOTH
                }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                if (rawType == AudioDeviceInfo.TYPE_HEARING_AID) {
                    return AudioOutputDeviceType.BLUETOOTH
                }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                if (rawType == AudioDeviceInfo.TYPE_USB_HEADSET) {
                    return AudioOutputDeviceType.HEADPHONES
                }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (rawType == AudioDeviceInfo.TYPE_HDMI_EARC) {
                    return AudioOutputDeviceType.EXTERNAL
                }
            }

            return when (rawType) {
                AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
                AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
                -> AudioOutputDeviceType.BLUETOOTH

                AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
                AudioDeviceInfo.TYPE_WIRED_HEADSET,
                -> AudioOutputDeviceType.HEADPHONES

                AudioDeviceInfo.TYPE_HDMI,
                AudioDeviceInfo.TYPE_HDMI_ARC,
                AudioDeviceInfo.TYPE_USB_DEVICE,
                AudioDeviceInfo.TYPE_USB_ACCESSORY,
                AudioDeviceInfo.TYPE_AUX_LINE,
                AudioDeviceInfo.TYPE_LINE_ANALOG,
                AudioDeviceInfo.TYPE_LINE_DIGITAL,
                AudioDeviceInfo.TYPE_DOCK,
                -> AudioOutputDeviceType.EXTERNAL

                else -> AudioOutputDeviceType.SPEAKER
            }
        }

        private fun isUserFacingOutputType(rawType: Int): Boolean {
            if (rawType == AudioDeviceInfo.TYPE_TELEPHONY ||
                rawType == AudioDeviceInfo.TYPE_BUILTIN_EARPIECE ||
                rawType == AudioDeviceInfo.TYPE_FM
            ) {
                return false
            }
            return true
        }

        private fun routePriority(type: AudioOutputDeviceType, rawType: Int): Int = when (type) {
            AudioOutputDeviceType.BLUETOOTH -> when (rawType) {
                AudioDeviceInfo.TYPE_BLUETOOTH_A2DP -> 45
                else -> 42
            }
            AudioOutputDeviceType.HEADPHONES -> 40
            AudioOutputDeviceType.EXTERNAL -> 30
            AudioOutputDeviceType.SPEAKER -> 10
        }

        private fun defaultLabelFor(type: AudioOutputDeviceType, rawType: Int): String = when (type) {
            AudioOutputDeviceType.SPEAKER -> "Speaker"
            AudioOutputDeviceType.HEADPHONES -> if (rawType == AudioDeviceInfo.TYPE_WIRED_HEADSET) {
                "Wired Headset"
            } else {
                "Headphones"
            }
            AudioOutputDeviceType.BLUETOOTH -> "Bluetooth Audio"
            AudioOutputDeviceType.EXTERNAL -> when (rawType) {
                AudioDeviceInfo.TYPE_HDMI, AudioDeviceInfo.TYPE_HDMI_ARC -> "HDMI Output"
                AudioDeviceInfo.TYPE_USB_DEVICE, AudioDeviceInfo.TYPE_USB_ACCESSORY -> "USB Audio"
                AudioDeviceInfo.TYPE_AUX_LINE, AudioDeviceInfo.TYPE_LINE_ANALOG -> "Line Out"
                else -> "External Output"
            }
        }
    }
}
