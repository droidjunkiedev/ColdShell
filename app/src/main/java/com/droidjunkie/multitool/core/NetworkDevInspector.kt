package com.droidjunkie.multitool.core

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.usb.UsbManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat
import java.io.File
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.NetworkInterface

data class WifiVpnSnapshot(
    val ssid: String,
    val bssid: String,
    val linkSpeedMbps: Int,
    val frequencyMhz: Int,
    val bandLabel: String,
    val rssiDbm: Int,
    val signalBars: Int, // 0..4
    val ipv4Addresses: List<String>,
    val ipv6Addresses: List<String>,
    val dnsServers: List<String>,
    val vpnActive: Boolean
)

data class UsbDeviceSummary(
    val deviceName: String,
    val productName: String,
    val vendorIdHex: String,
    val productIdHex: String,
    val deviceClass: Int
)

data class BluetoothDeviceSummary(
    val name: String,
    val address: String,
    val majorClassLabel: String,
    val batteryPercent: Int?
)

data class SystemDevStatus(
    val selinuxStatus: String,
    val verifiedBootState: String,
    val windowAnimationScale: Float,
    val transitionAnimationScale: Float,
    val animatorDurationScale: Float,
    val adbEnabled: Boolean,
    val devOptionsEnabled: Boolean,
    val adbStatusLabel: String = if (adbEnabled) "Enabled (USB)" else "Disabled",
    val devOptionsStatusLabel: String = if (devOptionsEnabled) "Enabled" else "Disabled"
)

object NetworkDevInspector {
    @Suppress("DEPRECATION")
    fun readWifiVpnSnapshot(context: Context): WifiVpnSnapshot {
        val wifiMgr = context.applicationContext.getSystemService(WifiManager::class.java)
        val info = runCatching { wifiMgr?.connectionInfo }.getOrNull()

        val rawSsid = info?.ssid?.trim('"').orEmpty()
        val ssid = when {
            rawSsid.isBlank() || rawSsid == "<unknown ssid>" -> "Unavailable (Grant Location)"
            else -> rawSsid
        }
        val bssid = info?.bssid ?: "Unavailable"
        val linkSpeed = info?.linkSpeed?.takeIf { it > 0 } ?: 0
        val freq = info?.frequency ?: 0
        val band = when {
            freq in 2400..2500 -> "2.4 GHz"
            freq in 4900..5900 -> "5 GHz"
            freq in 5925..7125 -> "6 GHz"
            else -> "Offline / N/A"
        }
        val rssi = info?.rssi ?: -127
        val bars = when {
            rssi <= -100 || freq == 0 -> 0
            rssi >= -55 -> 4
            rssi >= -67 -> 3
            rssi >= -78 -> 2
            else -> 1
        }

        val ipv4 = mutableListOf<String>()
        val ipv6 = mutableListOf<String>()
        var vpnByInterface = false

        runCatching {
            val ifaces = NetworkInterface.getNetworkInterfaces()
            while (ifaces != null && ifaces.hasMoreElements()) {
                val nif = ifaces.nextElement()
                if (!nif.isUp || nif.isLoopback) continue
                val n = nif.name.lowercase()
                if (n.startsWith("tun") || n.startsWith("ppp") || n.startsWith("wg") || n.startsWith("ipsec")) {
                    vpnByInterface = true
                }
                val addrs = nif.inetAddresses
                while (addrs.hasMoreElements()) {
                    val addr = addrs.nextElement()
                    if (addr.isLoopbackAddress) continue
                    when (addr) {
                        is Inet4Address -> addr.hostAddress?.let { ipv4 += "${nif.name}: $it" }
                        is Inet6Address -> if (!addr.isLinkLocalAddress) {
                            addr.hostAddress?.substringBefore('%')?.let { ipv6 += "${nif.name}: $it" }
                        }
                    }
                }
            }
        }

        // Safely check ConnectivityManager for DNS & TRANSPORT_VPN (may throw SecurityException since ACCESS_NETWORK_STATE is stripped)
        val dnsList = mutableListOf<String>()
        var vpnByCapabilities = false
        runCatching {
            val cm = context.getSystemService(ConnectivityManager::class.java)
            val active = cm?.activeNetwork
            if (active != null) {
                val caps = cm.getNetworkCapabilities(active)
                vpnByCapabilities = caps?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true
                val props = cm.getLinkProperties(active)
                props?.dnsServers?.forEach { it.hostAddress?.let(dnsList::add) }
            }
        }
        if (dnsList.isEmpty()) {
            // Read local DHCP DNS from WifiManager when ConnectivityManager is permission-restricted
            runCatching {
                val dhcp = wifiMgr?.dhcpInfo
                if (dhcp != null) {
                    if (dhcp.dns1 != 0) dnsList += intToIpv4(dhcp.dns1)
                    if (dhcp.dns2 != 0) dnsList += intToIpv4(dhcp.dns2)
                }
            }
        }

        return WifiVpnSnapshot(
            ssid = ssid,
            bssid = bssid,
            linkSpeedMbps = linkSpeed,
            frequencyMhz = freq,
            bandLabel = band,
            rssiDbm = rssi,
            signalBars = bars,
            ipv4Addresses = ipv4.distinct(),
            ipv6Addresses = ipv6.distinct(),
            dnsServers = dnsList.distinct(),
            vpnActive = vpnByInterface || vpnByCapabilities
        )
    }

    fun listUsbDevices(context: Context): List<UsbDeviceSummary> {
        val usbManager = context.getSystemService(UsbManager::class.java) ?: return emptyList()
        return runCatching {
            usbManager.deviceList.values.map { dev ->
                UsbDeviceSummary(
                    deviceName = dev.deviceName,
                    productName = dev.productName ?: dev.manufacturerName ?: "USB Device",
                    vendorIdHex = String.format("0x%04X", dev.vendorId),
                    productIdHex = String.format("0x%04X", dev.productId),
                    deviceClass = dev.deviceClass
                )
            }
        }.getOrDefault(emptyList())
    }

    @SuppressLint("MissingPermission")
    fun listPairedBluetoothDevices(context: Context): List<BluetoothDeviceSummary> {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) ==
                PackageManager.PERMISSION_GRANTED
            if (!granted) return emptyList()
        }
        val adapter = context.getSystemService(BluetoothManager::class.java)?.adapter ?: return emptyList()
        return runCatching {
            adapter.bondedDevices.orEmpty().map { device ->
                val battery = runCatching {
                    val m = device.javaClass.getMethod("getBatteryLevel")
                    (m.invoke(device) as? Int)?.takeIf { it in 0..100 }
                }.getOrNull()
                val majorClass = when (device.bluetoothClass?.majorDeviceClass) {
                    BluetoothClass.Device.Major.AUDIO_VIDEO -> "Audio / Video (SBC/AAC/LDAC)"
                    BluetoothClass.Device.Major.COMPUTER -> "Computer"
                    BluetoothClass.Device.Major.PHONE -> "Phone"
                    BluetoothClass.Device.Major.PERIPHERAL -> "HID Peripheral"
                    BluetoothClass.Device.Major.WEARABLE -> "Wearable"
                    else -> "Bluetooth Device"
                }
                BluetoothDeviceSummary(
                    name = device.name ?: "Unnamed Device",
                    address = device.address ?: "Unknown",
                    majorClassLabel = majorClass,
                    batteryPercent = battery
                )
            }.sortedBy { it.name.lowercase() }
        }.getOrDefault(emptyList())
    }

    fun readSystemDevStatus(context: Context): SystemDevStatus {
        val selinux = runCatching {
            val f = File("/sys/fs/selinux/enforce")
            when {
                f.exists() && f.canRead() -> if (f.readText().trim() == "1") "Enforcing" else "Permissive"
                else -> readSystemProperty("ro.boot.selinux").ifBlank { "Enforcing (Restricted)" }
            }
        }.getOrDefault("Enforcing (Restricted)")

        val verifiedBoot = readSystemProperty("ro.boot.verifiedbootstate")
            .ifBlank { readSystemProperty("ro.boot.flash.locked").let { if (it == "1") "Locked" else "Unknown" } }

        val cr = context.contentResolver
        val winScale = Settings.Global.getFloat(cr, Settings.Global.WINDOW_ANIMATION_SCALE, 1f)
        val transScale = Settings.Global.getFloat(cr, Settings.Global.TRANSITION_ANIMATION_SCALE, 1f)
        val animScale = Settings.Global.getFloat(cr, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)

        val adbGlobal = runCatching { Settings.Global.getInt(cr, Settings.Global.ADB_ENABLED, 0) }.getOrDefault(0)
        @Suppress("DEPRECATION")
        val adbSecure = runCatching { Settings.Secure.getInt(cr, Settings.Secure.ADB_ENABLED, 0) }.getOrDefault(0)
        val wifiAdbGlobal = runCatching { Settings.Global.getInt(cr, "adb_wifi_enabled", 0) }.getOrDefault(0)
        val wifiAdbSecure = runCatching { Settings.Secure.getInt(cr, "adb_wifi_enabled", 0) }.getOrDefault(0)
        val devGlobal = runCatching { Settings.Global.getInt(cr, Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, 0) }.getOrDefault(0)
        @Suppress("DEPRECATION")
        val devSecure = runCatching { Settings.Secure.getInt(cr, Settings.Secure.DEVELOPMENT_SETTINGS_ENABLED, 0) }.getOrDefault(0)

        val resolved = resolveAdbAndDevLabels(
            devGlobal = devGlobal,
            devSecure = devSecure,
            adbGlobal = adbGlobal,
            adbSecure = adbSecure,
            wifiAdbGlobal = wifiAdbGlobal,
            wifiAdbSecure = wifiAdbSecure,
            winScale = winScale,
            transScale = transScale,
            animScale = animScale
        )

        return SystemDevStatus(
            selinuxStatus = selinux,
            verifiedBootState = verifiedBoot,
            windowAnimationScale = winScale,
            transitionAnimationScale = transScale,
            animatorDurationScale = animScale,
            adbEnabled = resolved.adbEnabled,
            devOptionsEnabled = resolved.devOptionsEnabled,
            adbStatusLabel = resolved.adbLabel,
            devOptionsStatusLabel = resolved.devLabel
        )
    }

    internal data class ResolvedDevFlags(
        val devOptionsEnabled: Boolean,
        val devLabel: String,
        val adbEnabled: Boolean,
        val adbLabel: String
    )

    internal fun resolveAdbAndDevLabels(
        devGlobal: Int,
        devSecure: Int,
        adbGlobal: Int,
        adbSecure: Int,
        wifiAdbGlobal: Int,
        wifiAdbSecure: Int,
        winScale: Float,
        transScale: Float,
        animScale: Float
    ): ResolvedDevFlags {
        val usbAdb = adbGlobal == 1 || adbSecure == 1
        val wirelessAdb = wifiAdbGlobal == 1 || wifiAdbSecure == 1
        val anyAdb = usbAdb || wirelessAdb
        val nonDefaultScale = winScale != 1.0f || transScale != 1.0f || animScale != 1.0f
        val devEnabled = devGlobal == 1 || devSecure == 1 || anyAdb || nonDefaultScale

        val adbLabel = when {
            usbAdb && wirelessAdb -> "Enabled (USB + Wireless)"
            usbAdb -> "Enabled (USB)"
            wirelessAdb -> "Enabled (Wireless)"
            else -> "Disabled"
        }
        val devLabel = if (devEnabled) "Enabled" else "Disabled"
        return ResolvedDevFlags(devEnabled, devLabel, anyAdb, adbLabel)
    }

    private fun readSystemProperty(key: String): String {
        return runCatching {
            val cls = Class.forName("android.os.SystemProperties")
            val get = cls.getMethod("get", String::class.java)
            (get.invoke(null, key) as? String)?.trim().orEmpty()
        }.getOrDefault("")
    }

    private fun intToIpv4(ip: Int): String {
        return "${ip and 0xFF}.${(ip shr 8) and 0xFF}.${(ip shr 16) and 0xFF}.${(ip shr 24) and 0xFF}"
    }
}
