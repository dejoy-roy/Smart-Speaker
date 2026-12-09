package com.example.audio

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothA2dp
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.AudioPlaybackConfiguration
import android.media.audiofx.AudioEffect
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.example.model.AudioFxState
import com.example.model.BluetoothDeviceUiState
import com.example.model.PairedAudioDevice
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class BluetoothAudioMonitor(private val context: Context) {

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val bluetoothManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val bluetoothAdapter: BluetoothAdapter? = bluetoothManager?.adapter

    private val mainHandler = Handler(Looper.getMainLooper())

    private var a2dpProxy: BluetoothA2dp? = null
    private var headsetProxy: BluetoothProfile? = null
    private val knownBatteryByAddress = mutableMapOf<String, Int>()

    private val _bluetoothState = MutableStateFlow(BluetoothDeviceUiState())
    val bluetoothState: StateFlow<BluetoothDeviceUiState> = _bluetoothState.asStateFlow()

    private val _volumeState = MutableStateFlow(readCurrentVolumePair())
    val volumeState: StateFlow<Pair<Int, Int>> = _volumeState.asStateFlow()

    private val _isMusicActive = MutableStateFlow(audioManager.isMusicActive)
    val isMusicActive: StateFlow<Boolean> = _isMusicActive.asStateFlow()

    var onAudioSessionOpened: ((Int) -> Unit)? = null
    var onAudioSessionClosed: ((Int) -> Unit)? = null
    var onPlaybackStarted: (() -> Unit)? = null

    private val delayedRefreshRunnable = Runnable {
        refreshBluetoothStatus()
    }

    private val playbackReapplyRunnable = Runnable {
        onPlaybackStarted?.invoke()
    }

    private val settledPlaybackReapplyRunnable = Runnable {
        if (audioManager.isMusicActive) {
            onPlaybackStarted?.invoke()
        }
    }

    private val profileListener = object : BluetoothProfile.ServiceListener {
        override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
            if (profile == BluetoothProfile.A2DP) {
                a2dpProxy = proxy as? BluetoothA2dp
            } else if (profile == BluetoothProfile.HEADSET) {
                headsetProxy = proxy
            }
            refreshBluetoothStatus()
        }

        override fun onServiceDisconnected(profile: Int) {
            if (profile == BluetoothProfile.A2DP) {
                a2dpProxy = null
            } else if (profile == BluetoothProfile.HEADSET) {
                headsetProxy = null
            }
            refreshBluetoothStatus()
        }
    }

    private val audioDeviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
            refreshBluetoothStatus()
            scheduleSettledRefresh()
            schedulePlaybackReapply(immediate = false)
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
            refreshBluetoothStatus()
            scheduleSettledRefresh()
            schedulePlaybackReapply(immediate = false)
        }
    }

    private val playbackCallback = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        object : AudioManager.AudioPlaybackCallback() {
            override fun onPlaybackConfigChanged(configs: MutableList<AudioPlaybackConfiguration>?) {
                val hasMediaConfig = configs?.any { cfg ->
                    val usage = cfg.audioAttributes.usage
                    usage == android.media.AudioAttributes.USAGE_MEDIA ||
                        usage == android.media.AudioAttributes.USAGE_GAME ||
                        usage == android.media.AudioAttributes.USAGE_UNKNOWN
                } == true
                val active = audioManager.isMusicActive || hasMediaConfig
                val wasActive = _isMusicActive.value
                _isMusicActive.value = active
                if (active) {
                    schedulePlaybackReapply(immediate = !wasActive)
                }
            }
        }
    } else null

    private val volumeObserver = object : ContentObserver(mainHandler) {
        override fun onChange(selfChange: Boolean) {
            _volumeState.value = readCurrentVolumePair()
            _isMusicActive.value = audioManager.isMusicActive
        }
    }

    private val systemReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            when (intent?.action) {
                BluetoothAdapter.ACTION_STATE_CHANGED,
                BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED,
                BluetoothDevice.ACTION_ACL_CONNECTED,
                BluetoothDevice.ACTION_ACL_DISCONNECTED -> {
                    refreshBluetoothStatus()
                    scheduleSettledRefresh()
                }
                ACTION_BATTERY_LEVEL_CHANGED -> {
                    val device = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
                    } else {
                        @Suppress("DEPRECATION")
                        intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
                    }
                    val level = intent.getIntExtra(EXTRA_BATTERY_LEVEL, -1)
                    if (device != null && level in 0..100) {
                        knownBatteryByAddress[device.address] = level
                    }
                    refreshBluetoothStatus()
                }
                VOLUME_CHANGED_ACTION -> {
                    _volumeState.value = readCurrentVolumePair()
                }
                AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION -> {
                    val sessionId = intent.getIntExtra(AudioEffect.EXTRA_AUDIO_SESSION, -1)
                    if (sessionId > 0) {
                        onAudioSessionOpened?.invoke(sessionId)
                    }
                    refreshPlaybackActive()
                }
                AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION -> {
                    val sessionId = intent.getIntExtra(AudioEffect.EXTRA_AUDIO_SESSION, -1)
                    if (sessionId > 0) {
                        onAudioSessionClosed?.invoke(sessionId)
                    }
                    refreshPlaybackActive()
                }
            }
        }
    }

    private var isStarted = false

    fun start() {
        if (isStarted) return
        isStarted = true

        audioManager.registerAudioDeviceCallback(audioDeviceCallback, mainHandler)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            playbackCallback?.let { audioManager.registerAudioPlaybackCallback(it, mainHandler) }
        }
        context.contentResolver.registerContentObserver(
            Settings.System.CONTENT_URI,
            true,
            volumeObserver
        )

        val filter = IntentFilter().apply {
            addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
            addAction(BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED)
            addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
            addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
            addAction(ACTION_BATTERY_LEVEL_CHANGED)
            addAction(VOLUME_CHANGED_ACTION)
            addAction(AudioManager.ACTION_AUDIO_BECOMING_NOISY)
            addAction(AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION)
            addAction(AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION)
        }
        ContextCompat.registerReceiver(
            context,
            systemReceiver,
            filter,
            ContextCompat.RECEIVER_EXPORTED
        )

        attachProfileProxiesIfPermitted()
        refreshBluetoothStatus()
    }

    fun stop() {
        if (!isStarted) return
        isStarted = false

        mainHandler.removeCallbacks(delayedRefreshRunnable)
        mainHandler.removeCallbacks(playbackReapplyRunnable)
        mainHandler.removeCallbacks(settledPlaybackReapplyRunnable)
        runCatching { audioManager.unregisterAudioDeviceCallback(audioDeviceCallback) }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            playbackCallback?.let { runCatching { audioManager.unregisterAudioPlaybackCallback(it) } }
        }
        runCatching { context.contentResolver.unregisterContentObserver(volumeObserver) }
        runCatching { context.unregisterReceiver(systemReceiver) }

        a2dpProxy?.let { bluetoothAdapter?.closeProfileProxy(BluetoothProfile.A2DP, it) }
        headsetProxy?.let { bluetoothAdapter?.closeProfileProxy(BluetoothProfile.HEADSET, it) }
        a2dpProxy = null
        headsetProxy = null
    }

    fun onPermissionUpdated() {
        attachProfileProxiesIfPermitted()
        refreshBluetoothStatus()
    }

    fun setMasterVolume(index: Int) {
        val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        val clamped = index.coerceIn(0, max)
        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, clamped, 0)
        _volumeState.value = clamped to max
    }

    fun refreshPlaybackActive() {
        _isMusicActive.value = audioManager.isMusicActive
    }

    fun hasBluetoothPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    private fun scheduleSettledRefresh() {
        mainHandler.removeCallbacks(delayedRefreshRunnable)
        mainHandler.postDelayed(delayedRefreshRunnable, 450L)
    }

    private fun schedulePlaybackReapply(immediate: Boolean) {
        mainHandler.removeCallbacks(playbackReapplyRunnable)
        mainHandler.removeCallbacks(settledPlaybackReapplyRunnable)
        if (immediate) {
            onPlaybackStarted?.invoke()
        } else {
            mainHandler.postDelayed(playbackReapplyRunnable, 280L)
        }
        mainHandler.postDelayed(settledPlaybackReapplyRunnable, 900L)
    }

    private fun attachProfileProxiesIfPermitted() {
        if (!hasBluetoothPermission()) return
        val adapter = bluetoothAdapter ?: return
        if (a2dpProxy == null) {
            runCatching {
                adapter.getProfileProxy(context, profileListener, BluetoothProfile.A2DP)
            }
        }
        if (headsetProxy == null) {
            runCatching {
                adapter.getProfileProxy(context, profileListener, BluetoothProfile.HEADSET)
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun refreshBluetoothStatus() {
        val hasPermission = hasBluetoothPermission()
        val isBtEnabled = bluetoothAdapter?.isEnabled == true

        val audioOutputs = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        val btAudioOutput = audioOutputs.firstOrNull { info ->
            info.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                info.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                info.type == AudioDeviceInfo.TYPE_BLE_SPEAKER ||
                info.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                    info.type == AudioDeviceInfo.TYPE_BLE_BROADCAST)
        }

        val connectedProfileDevices = if (hasPermission && isBtEnabled) {
            val a2dpList = runCatching { a2dpProxy?.connectedDevices.orEmpty() }.getOrDefault(emptyList())
            val headsetList = runCatching { headsetProxy?.connectedDevices.orEmpty() }.getOrDefault(emptyList())
            (a2dpList + headsetList).distinctBy { it.address }
        } else {
            emptyList()
        }

        val primaryConnectedDevice = connectedProfileDevices.firstOrNull()
        val connectedAddresses = connectedProfileDevices.map { it.address }.toSet()

        val pairedAudioDevices = if (hasPermission && isBtEnabled) {
            runCatching { bluetoothAdapter?.bondedDevices.orEmpty() }
                .getOrDefault(emptySet())
                .filter { device ->
                    val majorClass = device.bluetoothClass?.majorDeviceClass
                    majorClass == BluetoothClass.Device.Major.AUDIO_VIDEO ||
                        majorClass == BluetoothClass.Device.Major.UNCATEGORIZED ||
                        connectedAddresses.contains(device.address)
                }
                .map { device ->
                    val battery = readBatteryLevel(device)
                    PairedAudioDevice(
                        name = device.name?.takeIf { it.isNotBlank() } ?: device.address,
                        address = device.address,
                        isConnected = connectedAddresses.contains(device.address),
                        batteryPercent = battery
                    )
                }
                .sortedByDescending { it.isConnected }
        } else {
            emptyList()
        }

        val isConnected = primaryConnectedDevice != null || btAudioOutput != null
        val resolvedName = primaryConnectedDevice?.name?.takeIf { it.isNotBlank() }
            ?: btAudioOutput?.productName?.toString()?.takeIf { it.isNotBlank() }

        val resolvedAddress = primaryConnectedDevice?.address?.takeIf { it.isNotBlank() }
            ?: btAudioOutput?.address?.takeIf { it.isNotBlank() }

        val resolvedBattery = primaryConnectedDevice?.let { readBatteryLevel(it) }
            ?: resolvedAddress?.let { knownBatteryByAddress[it] }

        val typeLabel = when (btAudioOutput?.type) {
            AudioDeviceInfo.TYPE_BLE_HEADSET,
            AudioDeviceInfo.TYPE_BLE_SPEAKER -> "LE Audio / BLE"
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP -> "Bluetooth A2DP"
            AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> "Bluetooth HFP"
            else -> if (primaryConnectedDevice != null) "Bluetooth Audio" else ""
        }

        _bluetoothState.value = BluetoothDeviceUiState(
            hasBluetoothPermission = hasPermission,
            isBluetoothEnabled = isBtEnabled,
            isConnected = isConnected,
            connectedDeviceName = resolvedName,
            connectedDeviceAddress = resolvedAddress,
            deviceTypeLabel = typeLabel,
            batteryPercent = resolvedBattery,
            pairedDevices = pairedAudioDevices
        )

        _volumeState.value = readCurrentVolumePair()
    }

    private fun readBatteryLevel(device: BluetoothDevice): Int? {
        knownBatteryByAddress[device.address]?.let { if (it in 0..100) return it }
        val reflected = runCatching {
            val method = device.javaClass.getMethod("getBatteryLevel")
            method.invoke(device) as? Int
        }.getOrNull()
        return reflected?.takeIf { it in 0..100 }?.also {
            knownBatteryByAddress[device.address] = it
        }
    }

    private fun readCurrentVolumePair(): Pair<Int, Int> {
        val current = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        return current to max
    }

    companion object {
        private const val ACTION_BATTERY_LEVEL_CHANGED =
            "android.bluetooth.device.action.BATTERY_LEVEL_CHANGED"
        private const val EXTRA_BATTERY_LEVEL =
            "android.bluetooth.device.extra.BATTERY_LEVEL"
        private const val VOLUME_CHANGED_ACTION =
            "android.media.VOLUME_CHANGED_ACTION"

        fun resolveProfileIdentity(state: BluetoothDeviceUiState): Pair<String, String> {
            if (!state.isConnected) {
                return AudioFxState.PHONE_SPEAKER_ID to "Phone Speaker"
            }
            val cleanAddress = state.connectedDeviceAddress?.trim()?.uppercase()
                ?.takeIf { it.isNotBlank() && it != "02:00:00:00:00:00" }
            val cleanName = state.connectedDeviceName?.trim()?.takeIf { it.isNotBlank() }

            val key = when {
                cleanAddress != null -> "bt:$cleanAddress"
                cleanName != null -> "name:${cleanName.lowercase()}"
                else -> "bt:unknown_speaker"
            }
            val displayName = cleanName ?: cleanAddress ?: "Bluetooth Speaker"
            return key to displayName
        }
    }
}
