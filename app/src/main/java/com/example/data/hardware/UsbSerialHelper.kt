package com.example.data.hardware

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbDeviceConnection
import android.hardware.usb.UsbEndpoint
import android.hardware.usb.UsbInterface
import android.hardware.usb.UsbManager
import android.os.Build
import androidx.core.content.ContextCompat
import java.io.ByteArrayOutputStream

data class UsbDeviceSummary(
    val deviceName: String,
    val manufacturer: String,
    val product: String,
    val vendorId: Int,
    val productId: Int,
    val interfaceCount: Int,
    val hasBulkOutEndpoint: Boolean,
    val hasBulkInEndpoint: Boolean,
    val hasPermission: Boolean,
    val rawDevice: UsbDevice
)

sealed interface UsbTransferResult {
    data class Success(val bytesTransferred: Int, val deviceLabel: String) : UsbTransferResult
    data class Failure(val reason: String) : UsbTransferResult
}

sealed interface UsbReceiveResult {
    data class Success(val data: ByteArray, val deviceLabel: String) : UsbReceiveResult
    data class Failure(val reason: String) : UsbReceiveResult
}

const val ACTION_USB_PERMISSION = "com.aistudio.cyberos.USB_PERMISSION"

class UsbSerialHelper(private val context: Context) {

    private val usbManager: UsbManager? =
        context.getSystemService(Context.USB_SERVICE) as? UsbManager

    val isUsbHostSupported: Boolean
        get() = usbManager != null

    fun registerEventsReceiver(onEvent: (permissionGranted: Boolean?, message: String?) -> Unit): BroadcastReceiver {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context, intent: Intent) {
                when (intent.action) {
                    ACTION_USB_PERMISSION -> {
                        val granted = intent.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED, false)
                        onEvent(
                            granted,
                            if (granted) "USB-Zugriff gewährt." else "USB-Berechtigung abgelehnt."
                        )
                    }
                    UsbManager.ACTION_USB_DEVICE_ATTACHED -> {
                        onEvent(null, "USB-Gerät angeschlossen.")
                    }
                    UsbManager.ACTION_USB_DEVICE_DETACHED -> {
                        onEvent(null, "USB-Gerät getrennt.")
                    }
                }
            }
        }
        val filter = IntentFilter().apply {
            addAction(ACTION_USB_PERMISSION)
            addAction(UsbManager.ACTION_USB_DEVICE_ATTACHED)
            addAction(UsbManager.ACTION_USB_DEVICE_DETACHED)
        }
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        return receiver
    }

    fun unregisterReceiver(receiver: BroadcastReceiver?) {
        if (receiver != null) {
            runCatching { context.unregisterReceiver(receiver) }
        }
    }

    fun listAttachedDevices(): List<UsbDeviceSummary> {
        val manager = usbManager ?: return emptyList()
        return manager.deviceList.values.map { device ->
            UsbDeviceSummary(
                deviceName = device.deviceName,
                manufacturer = device.manufacturerName ?: "USB-Gerät",
                product = device.productName ?: "Serial/USB Schnittstelle",
                vendorId = device.vendorId,
                productId = device.productId,
                interfaceCount = device.interfaceCount,
                hasBulkOutEndpoint = findEndpoint(device, UsbConstants.USB_DIR_OUT) != null,
                hasBulkInEndpoint = findEndpoint(device, UsbConstants.USB_DIR_IN) != null,
                hasPermission = manager.hasPermission(device),
                rawDevice = device
            )
        }
    }

    fun requestPermission(device: UsbDevice) {
        val manager = usbManager ?: return
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            PendingIntent.FLAG_MUTABLE
        } else {
            0
        }
        val pi = PendingIntent.getBroadcast(
            context,
            device.deviceId,
            Intent(ACTION_USB_PERMISSION).setPackage(context.packageName),
            flags
        )
        manager.requestPermission(device, pi)
    }

    fun sendEncryptedBytes(device: UsbDevice, data: ByteArray, timeoutMs: Int = 5000): UsbTransferResult {
        val manager = usbManager ?: return UsbTransferResult.Failure("USB-Host wird von diesem Gerät nicht unterstützt.")
        if (!manager.hasPermission(device)) {
            requestPermission(device)
            return UsbTransferResult.Failure("USB-Berechtigung angefordert. Bitte im Systemdialog bestätigen.")
        }
        val target = findEndpoint(device, UsbConstants.USB_DIR_OUT)
            ?: return UsbTransferResult.Failure("Kein Serial/Bulk-OUT-Endpunkt auf diesem Gerät gefunden.")

        val connection = manager.openDevice(device)
            ?: return UsbTransferResult.Failure("Verbindung zum USB-Gerät konnte nicht geöffnet werden.")

        return try {
            val (usbInterface, endpoint) = target
            if (!connection.claimInterface(usbInterface, true)) {
                return UsbTransferResult.Failure("USB-Schnittstelle ist bereits belegt.")
            }
            configureCdcLineCoding(connection, usbInterface.id)
            val chunkSize = endpoint.maxPacketSize.coerceAtLeast(64).coerceAtMost(16_384)
            var offset = 0
            while (offset < data.size) {
                val len = minOf(chunkSize, data.size - offset)
                val slice = data.copyOfRange(offset, offset + len)
                val sent = connection.bulkTransfer(endpoint, slice, len, timeoutMs)
                if (sent < 0) {
                    return UsbTransferResult.Failure("USB-Transfer bei Byte $offset unterbrochen (Fehler $sent).")
                }
                offset += sent
            }
            connection.releaseInterface(usbInterface)
            UsbTransferResult.Success(
                bytesTransferred = offset,
                deviceLabel = device.productName ?: device.deviceName
            )
        } finally {
            connection.close()
        }
    }

    fun receiveEncryptedBytes(device: UsbDevice, timeoutMs: Int = 6000, maxBytes: Int = 5 * 1024 * 1024): UsbReceiveResult {
        val manager = usbManager ?: return UsbReceiveResult.Failure("USB-Host wird nicht unterstützt.")
        if (!manager.hasPermission(device)) {
            requestPermission(device)
            return UsbReceiveResult.Failure("USB-Berechtigung angefordert. Bitte im Systemdialog bestätigen.")
        }
        val target = findEndpoint(device, UsbConstants.USB_DIR_IN)
            ?: return UsbReceiveResult.Failure("Kein Serial/Bulk-IN-Endpunkt auf diesem Gerät gefunden.")

        val connection = manager.openDevice(device)
            ?: return UsbReceiveResult.Failure("USB-Gerät konnte nicht geöffnet werden.")

        return try {
            val (usbInterface, endpoint) = target
            if (!connection.claimInterface(usbInterface, true)) {
                return UsbReceiveResult.Failure("USB-Schnittstelle ist belegt.")
            }
            configureCdcLineCoding(connection, usbInterface.id)
            val buf = ByteArray(endpoint.maxPacketSize.coerceAtLeast(64).coerceAtMost(16_384))
            val out = ByteArrayOutputStream()
            var emptyReads = 0
            while (out.size() < maxBytes) {
                val read = connection.bulkTransfer(endpoint, buf, buf.size, timeoutMs)
                if (read > 0) {
                    out.write(buf, 0, read)
                    emptyReads = 0
                } else {
                    emptyReads++
                    if (out.size() > 0 || emptyReads >= 2) break
                }
            }
            connection.releaseInterface(usbInterface)
            val resultBytes = out.toByteArray()
            if (resultBytes.isEmpty()) {
                UsbReceiveResult.Failure("Keine Daten vom Serial-USB-Gerät empfangen.")
            } else {
                UsbReceiveResult.Success(resultBytes, device.productName ?: device.deviceName)
            }
        } finally {
            connection.close()
        }
    }

    /**
     * Standard USB CDC/ACM 115200 8N1 line coding setup (best-effort; non-CDC devices safely ignore it).
     */
    private fun configureCdcLineCoding(connection: UsbDeviceConnection, interfaceIndex: Int) {
        val baud = 115200
        val lineCoding = byteArrayOf(
            (baud and 0xFF).toByte(),
            ((baud shr 8) and 0xFF).toByte(),
            ((baud shr 16) and 0xFF).toByte(),
            ((baud shr 24) and 0xFF).toByte(),
            0x00, // 1 stop bit
            0x00, // no parity
            0x08  // 8 data bits
        )
        runCatching {
            // SET_LINE_CODING (0x20)
            connection.controlTransfer(0x21, 0x20, 0, interfaceIndex, lineCoding, lineCoding.size, 500)
            // SET_CONTROL_LINE_STATE (0x22) DTR + RTS
            connection.controlTransfer(0x21, 0x22, 0x03, interfaceIndex, null, 0, 500)
        }
    }

    private fun findEndpoint(device: UsbDevice, direction: Int): Pair<UsbInterface, UsbEndpoint>? {
        for (i in 0 until device.interfaceCount) {
            val iface = device.getInterface(i)
            for (j in 0 until iface.endpointCount) {
                val ep = iface.getEndpoint(j)
                if (ep.direction == direction &&
                    (ep.type == UsbConstants.USB_ENDPOINT_XFER_BULK || ep.type == UsbConstants.USB_ENDPOINT_XFER_INT)
                ) {
                    return iface to ep
                }
            }
        }
        return null
    }
}
