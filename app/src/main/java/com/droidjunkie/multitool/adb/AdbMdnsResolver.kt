package com.droidjunkie.multitool.adb

import android.annotation.SuppressLint
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.os.ext.SdkExtensions
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.Executors

class AdbMdnsResolver(context: Context) {

    companion object {
        const val SERVICE_PAIRING = "_adb-tls-pairing._tcp."
        const val SERVICE_CONNECT = "_adb-tls-connect._tcp."
    }

    private val appContext = context.applicationContext
    private val nsdManager = appContext.getSystemService(Context.NSD_SERVICE) as NsdManager
    private val wifiManager = appContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
    private val connectivityManager =
        appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    private val resolveExecutor = Executors.newSingleThreadExecutor()

    private var multicastLock: WifiManager.MulticastLock? = null

    private val _pairingPort = MutableStateFlow<Int?>(null)
    val pairingPort: StateFlow<Int?> = _pairingPort.asStateFlow()

    private val _connectPort = MutableStateFlow<Int?>(null)
    val connectPort: StateFlow<Int?> = _connectPort.asStateFlow()

    private var pairingListener: NsdManager.DiscoveryListener? = null
    private var connectListener: NsdManager.DiscoveryListener? = null
    private var activePairingServiceName: String? = null
    private var activeConnectServiceName: String? = null

    fun startDiscovery() {
        stopDiscovery()

        runCatching {
            multicastLock = wifiManager.createMulticastLock("ColdShellAdbMdns").apply {
                setReferenceCounted(false)
                acquire()
            }
        }

        val pListener = createDiscoveryListener(
            serviceType = SERVICE_PAIRING,
            onServiceNameTracked = { activePairingServiceName = it },
            getTrackedName = { activePairingServiceName },
            onPortResolved = { port -> _pairingPort.value = port }
        )
        val cListener = createDiscoveryListener(
            serviceType = SERVICE_CONNECT,
            onServiceNameTracked = { activeConnectServiceName = it },
            getTrackedName = { activeConnectServiceName },
            onPortResolved = { port -> _connectPort.value = port }
        )

        pairingListener = pListener
        connectListener = cListener

        val wifiNetwork = findActiveWifiNetwork()
        discoverServiceBound(SERVICE_PAIRING, wifiNetwork, pListener)
        discoverServiceBound(SERVICE_CONNECT, wifiNetwork, cListener)
    }

    fun stopDiscovery() {
        pairingListener?.let { runCatching { nsdManager.stopServiceDiscovery(it) } }
        connectListener?.let { runCatching { nsdManager.stopServiceDiscovery(it) } }
        pairingListener = null
        connectListener = null
        activePairingServiceName = null
        activeConnectServiceName = null

        runCatching {
            if (multicastLock?.isHeld == true) {
                multicastLock?.release()
            }
        }
        multicastLock = null
    }

    fun shutdown() {
        stopDiscovery()
        runCatching { resolveExecutor.shutdownNow() }
    }

    @SuppressLint("MissingPermission")
    private fun findActiveWifiNetwork(): Network? {
        val cm = connectivityManager ?: return null
        return runCatching {
            @Suppress("DEPRECATION")
            cm.allNetworks.firstOrNull { network ->
                val caps = cm.getNetworkCapabilities(network)
                caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
            }
        }.getOrNull()
    }

    private fun discoverServiceBound(
        serviceType: String,
        wifiNetwork: Network?,
        listener: NsdManager.DiscoveryListener
    ) {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && wifiNetwork != null) {
                nsdManager.discoverServices(
                    serviceType,
                    NsdManager.PROTOCOL_DNS_SD,
                    wifiNetwork,
                    resolveExecutor,
                    listener
                )
            } else {
                nsdManager.discoverServices(serviceType, NsdManager.PROTOCOL_DNS_SD, listener)
            }
        }
    }

    private fun createDiscoveryListener(
        serviceType: String,
        onServiceNameTracked: (String) -> Unit,
        getTrackedName: () -> String?,
        onPortResolved: (Int?) -> Unit
    ): NsdManager.DiscoveryListener {
        return object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(regType: String) {}

            override fun onServiceFound(serviceInfo: NsdServiceInfo) {
                if (serviceInfo.serviceType.contains(serviceType.trimEnd('.'))) {
                    onServiceNameTracked(serviceInfo.serviceName)
                    resolveServiceInfo(serviceInfo, onPortResolved)
                }
            }

            override fun onServiceLost(serviceInfo: NsdServiceInfo) {
                val tracked = getTrackedName()
                if (tracked == null || tracked == serviceInfo.serviceName) {
                    onPortResolved(null)
                }
            }

            override fun onDiscoveryStopped(serviceType: String) {}
            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {}
            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {}
        }
    }

    private fun resolveServiceInfo(
        serviceInfo: NsdServiceInfo,
        onPortResolved: (Int?) -> Unit
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE ||
            (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
                SdkExtensions.getExtensionVersion(Build.VERSION_CODES.TIRAMISU) >= 7)
        ) {
            runCatching {
                nsdManager.registerServiceInfoCallback(
                    serviceInfo,
                    resolveExecutor,
                    object : NsdManager.ServiceInfoCallback {
                        override fun onServiceInfoCallbackRegistrationFailed(errorCode: Int) {}

                        override fun onServiceUpdated(updatedInfo: NsdServiceInfo) {
                            if (updatedInfo.port > 0) {
                                onPortResolved(updatedInfo.port)
                                runCatching { nsdManager.unregisterServiceInfoCallback(this) }
                            }
                        }

                        override fun onServiceLost() {}
                        override fun onServiceInfoCallbackUnregistered() {}
                    }
                )
            }
        } else {
            @Suppress("DEPRECATION")
            runCatching {
                nsdManager.resolveService(serviceInfo, object : NsdManager.ResolveListener {
                    override fun onResolveFailed(info: NsdServiceInfo, errorCode: Int) {}

                    override fun onServiceResolved(resolved: NsdServiceInfo) {
                        if (resolved.port > 0) {
                            onPortResolved(resolved.port)
                        }
                    }
                })
            }
        }
    }
}
