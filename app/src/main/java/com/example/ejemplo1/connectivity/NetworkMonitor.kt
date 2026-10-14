package com.example.ejemplo1.connectivity

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities

class NetworkMonitor(context: Context) {

    private val cm =
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    private var listener: ((Boolean) -> Unit)? = null

    private val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            listener?.invoke(isOnline())
        }

        override fun onLost(network: Network) {
            listener?.invoke(isOnline())
        }

        override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
            listener?.invoke(isOnline())
        }
    }

    fun start(onChange: (Boolean) -> Unit) {
        listener = onChange
        cm.registerDefaultNetworkCallback(callback)
        onChange(isOnline())
    }

    fun stop() {
        runCatching { cm.unregisterNetworkCallback(callback) }
    }

    fun isOnline(): Boolean {
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    fun isWifi(): Boolean {
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
    }

    fun isMobile(): Boolean {
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)
    }

    fun networkLabel(): String = when {
        !isOnline() -> "Sin conexión a internet"
        isWifi() -> "Conectado por Wi-Fi"
        isMobile() -> "Conectado por datos móviles"
        else -> "Conectividad desconocida"
    }
}
