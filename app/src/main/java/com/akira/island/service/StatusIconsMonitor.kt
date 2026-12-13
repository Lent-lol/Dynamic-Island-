package com.akira.island.service

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.WifiInfo
import android.os.Build
import android.telephony.SignalStrength
import android.telephony.TelephonyCallback
import android.telephony.TelephonyDisplayInfo
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Данные для значков в строке состояния, которую рисует остров в режиме «Строка состояния»:
 * Wi-Fi, мобильная сеть, VPN и режим звука. Батарея берётся из IslandBus. Следим только пока режим включён.
 */
object StatusIcons {
    private val wifi = MutableStateFlow(-1)
    private val cell = MutableStateFlow(-1)
    private val cellKind = MutableStateFlow("")
    private val vpnOn = MutableStateFlow(false)
    private val ringer = MutableStateFlow(AudioManager.RINGER_MODE_NORMAL)

    /** Уровень Wi-Fi 0..4, -1 — не подключён. */
    val wifiLevel: StateFlow<Int> = wifi

    /** Уровень мобильной сети 0..4, -1 — данных нет (нет разрешения или SIM). */
    val cellLevel: StateFlow<Int> = cell

    /** Подпись типа сети: «5G», «4G+», «4G», «3G», «2G» или пусто. */
    val cellType: StateFlow<String> = cellKind
    val vpn: StateFlow<Boolean> = vpnOn

    /** AudioManager.RINGER_MODE_*. */
    val ringerMode: StateFlow<Int> = ringer

    private var started = false
    private var connectivity: ConnectivityManager? = null
    private var wifiCallback: ConnectivityManager.NetworkCallback? = null
    private var vpnCallback: ConnectivityManager.NetworkCallback? = null
    private var telephony: TelephonyManager? = null
    private var cellCallback: Any? = null
    private var ringerReceiver: BroadcastReceiver? = null

    fun start(context: Context) {
        if (started) return
        started = true
        val app = context.applicationContext
        startConnectivity(app)
        startRinger(app)
        startCellular(app)
    }

    fun stop(context: Context) {
        if (!started) return
        started = false
        val app = context.applicationContext
        connectivity?.let { cm ->
            wifiCallback?.let { runCatching { cm.unregisterNetworkCallback(it) } }
            vpnCallback?.let { runCatching { cm.unregisterNetworkCallback(it) } }
        }
        wifiCallback = null
        vpnCallback = null
        ringerReceiver?.let { runCatching { app.unregisterReceiver(it) } }
        ringerReceiver = null
        if (Build.VERSION.SDK_INT >= 31) {
            (cellCallback as? TelephonyCallback)?.let { cb -> runCatching { telephony?.unregisterTelephonyCallback(cb) } }
        }
        cellCallback = null
        wifi.value = -1
        cell.value = -1
        cellKind.value = ""
        vpnOn.value = false
    }

    private fun startConnectivity(app: Context) {
        val cm = app.getSystemService(ConnectivityManager::class.java) ?: return
        connectivity = cm
        val wifiCb = object : ConnectivityManager.NetworkCallback() {
            override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                val info = caps.transportInfo as? WifiInfo
                wifi.value = if (info != null) wifiLevelOf(info.rssi) else 3
            }

            override fun onLost(network: Network) {
                wifi.value = -1
            }
        }
        wifiCallback = wifiCb
        runCatching {
            cm.registerNetworkCallback(
                NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_WIFI).build(), wifiCb,
            )
        }
        val vpnCb = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                vpnOn.value = true
            }

            override fun onLost(network: Network) {
                vpnOn.value = false
            }
        }
        vpnCallback = vpnCb
        runCatching {
            cm.registerNetworkCallback(
                NetworkRequest.Builder()
                    .addTransportType(NetworkCapabilities.TRANSPORT_VPN)
                    .removeCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)
                    .build(),
                vpnCb,
            )
        }
    }

    private fun wifiLevelOf(rssi: Int): Int = when {
        rssi >= -55 -> 4
        rssi >= -65 -> 3
        rssi >= -75 -> 2
        rssi >= -85 -> 1
        else -> 0
    }

    private fun startRinger(app: Context) {
        val am = app.getSystemService(AudioManager::class.java) ?: return
        ringer.value = am.ringerMode
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                ringer.value = am.ringerMode
            }
        }
        ringerReceiver = receiver
        runCatching {
            ContextCompat.registerReceiver(
                app, receiver, IntentFilter(AudioManager.RINGER_MODE_CHANGED_ACTION), ContextCompat.RECEIVER_NOT_EXPORTED,
            )
        }
    }

    private fun startCellular(app: Context) {
        if (Build.VERSION.SDK_INT < 31) return
        if (ContextCompat.checkSelfPermission(app, Manifest.permission.READ_PHONE_STATE) != PackageManager.PERMISSION_GRANTED) return
        val tm = app.getSystemService(TelephonyManager::class.java) ?: return
        telephony = tm
        val callback = CellCallback()
        cellCallback = callback
        runCatching { tm.registerTelephonyCallback(app.mainExecutor, callback) }
    }

    private class CellCallback : TelephonyCallback(),
        TelephonyCallback.SignalStrengthsListener,
        TelephonyCallback.DisplayInfoListener {
        override fun onSignalStrengthsChanged(signalStrength: SignalStrength) {
            cell.value = signalStrength.level
        }

        override fun onDisplayInfoChanged(telephonyDisplayInfo: TelephonyDisplayInfo) {
            cellKind.value = networkLabel(telephonyDisplayInfo)
        }
    }

    private fun networkLabel(info: TelephonyDisplayInfo): String = when (info.overrideNetworkType) {
        3, 4, 5 -> "5G" // NR_NSA, NR_NSA_MMWAVE, NR_ADVANCED
        1, 2 -> "4G+" // LTE_CA, LTE_ADVANCED_PRO
        else -> when (info.networkType) {
            20 -> "5G"
            13 -> "4G"
            3, 8, 9, 10, 15 -> "3G"
            1, 2, 4, 7, 11 -> "2G"
            else -> ""
        }
    }
}
