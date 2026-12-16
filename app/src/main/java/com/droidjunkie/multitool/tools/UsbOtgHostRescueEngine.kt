package com.droidjunkie.multitool.tools

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbEndpoint
import android.hardware.usb.UsbInterface
import android.hardware.usb.UsbManager
import android.os.Build
import androidx.compose.runtime.Immutable
import com.droidjunkie.multitool.core.CrashLogger
import com.droidjunkie.multitool.core.FaultIsolatedScope
import java.nio.ByteBuffer
import java.nio.ByteOrder

enum class UsbAndroidInterfaceMode(val label: String) {
    ADB("ADB Bulk Interface"),
    FASTBOOT("Fastboot Bootloader"),
    GENERIC_USB("USB Device")
}

@Immutable
data class UsbRescueTarget(
    val deviceId: Int,
    val deviceName: String,
    val productLabel: String,
    val vendorIdHex: String,
    val productIdHex: String,
    val mode: UsbAndroidInterfaceMode,
    val interfaceIndex: Int,
    val hasPermission: Boolean
)

/**
 * USB-C Phone-to-Phone ADB & Fastboot Host-Mode Rescue Engine using Android UsbManager
 * bulk IN/OUT endpoints (ADB: class 0xFF / subclass 0x42 / protocol 0x01;
 * Fastboot: class 0xFF / subclass 0x42 / protocol 0x03).
 */
object UsbOtgHostRescueEngine {
    private const val SUBSYSTEM = "UsbOtgRescue"
    const val ACTION_USB_PERMISSION = "com.droidjunkie.multitool.ACTION_USB_RESCUE_PERMISSION"

    private const val CLASS_VENDOR = 0xFF
    private const val SUBCLASS_ADB = 0x42
    private const val PROTOCOL_ADB = 0x01
    private const val PROTOCOL_FASTBOOT = 0x03

    fun scanConnectedTargets(context: Context): List<UsbRescueTarget> {
        val usbMgr = runCatching {
            context.getSystemService(Context.USB_SERVICE) as? UsbManager
        }.getOrNull() ?: return emptyList()

        return usbMgr.deviceList.values.mapNotNull { dev ->
            val match = findAndroidInterface(dev)
            val mode = match?.first ?: UsbAndroidInterfaceMode.GENERIC_USB
            val idx = match?.second ?: 0
            UsbRescueTarget(
                deviceId = dev.deviceId,
                deviceName = dev.deviceName,
                productLabel = dev.productName ?: dev.manufacturerName ?: "Android USB Device",
                vendorIdHex = String.format("0x%04X", dev.vendorId),
                productIdHex = String.format("0x%04X", dev.productId),
                mode = mode,
                interfaceIndex = idx,
                hasPermission = usbMgr.hasPermission(dev)
            )
        }
    }

    fun requestUsbPermission(context: Context, deviceName: String): Boolean {
        val usbMgr = context.getSystemService(Context.USB_SERVICE) as? UsbManager ?: return false
        val device = usbMgr.deviceList[deviceName] ?: return false
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
        val pi = PendingIntent.getBroadcast(context, device.deviceId, Intent(ACTION_USB_PERMISSION).setPackage(context.packageName), flags)
        usbMgr.requestPermission(device, pi)
        return true
    }

    /**
     * Sends a standard Fastboot ASCII command (`getvar:all`, `reboot`, `reboot-bootloader`,
     * `oem device-info`) over USB-C OTG bulk endpoints and streams INFO/OKAY/FAIL responses.
     */
    suspend fun sendFastbootCommand(
        context: Context,
        deviceName: String,
        command: String
    ): Pair<Boolean, List<String>> = FaultIsolatedScope.runIsolated(
        subsystem = SUBSYSTEM,
        timeoutMs = 8_000L,
        fallback = false to listOf("[!] Fastboot USB transfer timed out after 8s.")
    ) {
        val usbMgr = context.getSystemService(Context.USB_SERVICE) as? UsbManager
            ?: return@runIsolated false to listOf("[!] UsbManager unavailable.")
        val device = usbMgr.deviceList[deviceName]
            ?: return@runIsolated false to listOf("[!] Target USB device disconnected.")
        if (!usbMgr.hasPermission(device)) {
            requestUsbPermission(context, deviceName)
            return@runIsolated false to listOf("[WARN] Grant Android USB Host permission prompt, then retry.")
        }

        val intfPair = findAndroidInterface(device)
            ?: return@runIsolated false to listOf("[!] Device does not expose an ADB/Fastboot interface.")
        val usbInterface = device.getInterface(intfPair.second)
        val (epIn, epOut) = findBulkEndpoints(usbInterface)
            ?: return@runIsolated false to listOf("[!] Bulk IN/OUT endpoints not found.")

        val conn = usbMgr.openDevice(device)
            ?: return@runIsolated false to listOf("[!] Failed opening USB device connection.")

        val lines = mutableListOf<String>()
        try {
            if (!conn.claimInterface(usbInterface, true)) {
                return@runIsolated false to listOf("[!] Could not claim Fastboot USB interface.")
            }
            val cmdBytes = command.toByteArray(Charsets.US_ASCII)
            val sent = conn.bulkTransfer(epOut, cmdBytes, cmdBytes.size, 3000)
            if (sent < 0) {
                return@runIsolated false to listOf("[!] Bulk OUT write failed (rc=$sent).")
            }
            lines += "> fastboot $command"

            val rxBuf = ByteArray(256)
            var ok = false
            repeat(64) {
                val n = conn.bulkTransfer(epIn, rxBuf, rxBuf.size, 2500)
                if (n <= 0) return@repeat
                val reply = String(rxBuf, 0, n, Charsets.US_ASCII).trim()
                when {
                    reply.startsWith("INFO") -> lines += reply.removePrefix("INFO").trim()
                    reply.startsWith("OKAY") -> {
                        lines += "[OK] ${reply.removePrefix("OKAY").trim().ifBlank { "OKAY" }}"
                        ok = true
                        return@runIsolated true to lines
                    }
                    reply.startsWith("FAIL") -> {
                        lines += "[!] FAIL: ${reply.removePrefix("FAIL").trim()}"
                        return@runIsolated false to lines
                    }
                    else -> lines += reply
                }
            }
            ok to lines
        } catch (e: Exception) {
            CrashLogger.logError(SUBSYSTEM, "Fastboot USB bulk command failed", e)
            false to (lines + "[!] ${e.message}")
        } finally {
            runCatching { conn.releaseInterface(usbInterface) }
            runCatching { conn.close() }
        }
    }

    /**
     * Sends an ADB USB bulk handshake (`CNXN`) + `shell:<cmd>` packet over USB-C OTG to a
     * secondary Android device with USB Debugging enabled.
     */
    suspend fun sendAdbShellOverUsb(
        context: Context,
        deviceName: String,
        shellCommand: String
    ): Pair<Boolean, List<String>> = FaultIsolatedScope.runIsolated(
        subsystem = SUBSYSTEM,
        timeoutMs = 8_000L,
        fallback = false to listOf("[!] USB ADB command timed out after 8s.")
    ) {
        val usbMgr = context.getSystemService(Context.USB_SERVICE) as? UsbManager
            ?: return@runIsolated false to listOf("[!] UsbManager unavailable.")
        val device = usbMgr.deviceList[deviceName]
            ?: return@runIsolated false to listOf("[!] Target USB device disconnected.")
        if (!usbMgr.hasPermission(device)) {
            requestUsbPermission(context, deviceName)
            return@runIsolated false to listOf("[WARN] Grant Android USB Host permission prompt, then retry.")
        }

        val intfPair = findAndroidInterface(device)
            ?: return@runIsolated false to listOf("[!] No ADB USB bulk interface found on target phone.")
        val usbInterface = device.getInterface(intfPair.second)
        val (epIn, epOut) = findBulkEndpoints(usbInterface)
            ?: return@runIsolated false to listOf("[!] Bulk endpoints unavailable.")

        val conn = usbMgr.openDevice(device)
            ?: return@runIsolated false to listOf("[!] Could not open USB host connection.")

        val logs = mutableListOf("> adb -d shell \"$shellCommand\"")
        try {
            conn.claimInterface(usbInterface, true)
            val cnxnPayload = "host::features=shell_v2,cmd\u0000".toByteArray()
            writeUsbAdbPacket(conn, epOut, 0x4E584E43, 0x01000001, 256 * 1024, cnxnPayload)

            val rxHdr = ByteArray(24)
            val r1 = conn.bulkTransfer(epIn, rxHdr, 24, 3000)
            if (r1 < 24) {
                logs += "[WARN] Target phone did not reply to ADB CNXN (accept RSA prompt on target screen)."
                return@runIsolated false to logs
            }
            val openPayload = "shell:$shellCommand\u0000".toByteArray()
            writeUsbAdbPacket(conn, epOut, 0x4E45504F, 1, 0, openPayload)

            val dataBuf = ByteArray(4096)
            val n = conn.bulkTransfer(epIn, dataBuf, dataBuf.size, 3000)
            if (n > 0) {
                logs += String(dataBuf, 0, n, Charsets.UTF_8).replace(Regex("[^\\x20-\\x7E\\n]"), "").trim()
            }
            logs += "[OK] USB ADB packet exchange complete."
            true to logs
        } catch (e: Exception) {
            CrashLogger.logError(SUBSYSTEM, "USB ADB shell failed", e)
            false to (logs + "[!] ${e.message}")
        } finally {
            runCatching { conn.releaseInterface(usbInterface) }
            runCatching { conn.close() }
        }
    }

    private fun writeUsbAdbPacket(
        conn: android.hardware.usb.UsbDeviceConnection,
        epOut: UsbEndpoint,
        cmd: Int,
        arg0: Int,
        arg1: Int,
        payload: ByteArray
    ) {
        var checksum = 0
        for (b in payload) checksum += (b.toInt() and 0xFF)
        val hdr = ByteBuffer.allocate(24).order(ByteOrder.LITTLE_ENDIAN)
            .putInt(cmd).putInt(arg0).putInt(arg1)
            .putInt(payload.size).putInt(checksum).putInt(cmd xor -1)
            .array()
        conn.bulkTransfer(epOut, hdr, hdr.size, 2000)
        if (payload.isNotEmpty()) {
            conn.bulkTransfer(epOut, payload, payload.size, 2000)
        }
    }

    private fun findAndroidInterface(device: UsbDevice): Pair<UsbAndroidInterfaceMode, Int>? {
        for (i in 0 until device.interfaceCount) {
            val intf = device.getInterface(i)
            if (intf.interfaceClass == CLASS_VENDOR && intf.interfaceSubclass == SUBCLASS_ADB) {
                return when (intf.interfaceProtocol) {
                    PROTOCOL_ADB -> UsbAndroidInterfaceMode.ADB to i
                    PROTOCOL_FASTBOOT -> UsbAndroidInterfaceMode.FASTBOOT to i
                    else -> continue
                }
            }
        }
        return null
    }

    private fun findBulkEndpoints(intf: UsbInterface): Pair<UsbEndpoint, UsbEndpoint>? {
        var epIn: UsbEndpoint? = null
        var epOut: UsbEndpoint? = null
        for (i in 0 until intf.endpointCount) {
            val ep = intf.getEndpoint(i)
            if (ep.type == UsbConstants.USB_ENDPOINT_XFER_BULK) {
                if (ep.direction == UsbConstants.USB_DIR_IN) epIn = ep
                else if (ep.direction == UsbConstants.USB_DIR_OUT) epOut = ep
            }
        }
        return if (epIn != null && epOut != null) epIn to epOut else null
    }
}
