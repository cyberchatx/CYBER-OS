package com.example.data.hardware

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothServerSocket
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.nfc.NdefMessage
import android.nfc.NdefRecord
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.nfc.tech.Ndef
import android.os.Build
import android.util.Base64
import androidx.core.content.ContextCompat
import org.json.JSONObject
import java.io.DataInputStream
import java.io.DataOutputStream
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.util.UUID

data class PairedBtDevice(
    val name: String,
    val addressMasked: String,
    val address: String,
    val bondStateLabel: String,
    val rawDevice: BluetoothDevice?
)

data class CyberPairingPayload(
    val name: String,
    val phoneNumber: String,
    val publicKeyBase64: String,
    val fingerprint: String,
    val timestamp: Long,
    val ownerUid: String = ""
)

data class HardwarePairingStatus(
    val hasBluetooth: Boolean,
    val isBluetoothEnabled: Boolean,
    val hasPermission: Boolean,
    val hasNfc: Boolean,
    val isNfcEnabled: Boolean,
    val pairedDevices: List<PairedBtDevice>
)

private const val PAIRING_MAGIC = "CYBER_PAIR_V1"
private const val MAX_TRANSFER_BYTES = 20 * 1024 * 1024 // 20 MB safety cap
private val PAIRING_RFCOMM_UUID: UUID = UUID.fromString("a6c9d2e0-7f1b-4c58-9e42-c7b3091f54a1")
private val MIGRATION_RFCOMM_UUID: UUID = UUID.fromString("d4f1c832-3e21-4a79-b2e5-92a7f31c6d08")

class CyberPairingHelper(private val context: Context) {

    private val bluetoothManager: BluetoothManager? =
        context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val bluetoothAdapter: BluetoothAdapter?
        get() = bluetoothManager?.adapter
    private val nfcAdapter: NfcAdapter? = NfcAdapter.getDefaultAdapter(context)

    @Volatile
    private var activePairingServer: BluetoothServerSocket? = null

    @Volatile
    private var activeMigrationServer: BluetoothServerSocket? = null

    fun hasBluetoothPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(context, android.Manifest.permission.BLUETOOTH_CONNECT) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    @SuppressLint("MissingPermission")
    fun inspectStatus(): HardwarePairingStatus {
        val adapter = bluetoothAdapter
        val perm = hasBluetoothPermission()
        val paired = if (adapter != null && perm) {
            runCatching {
                adapter.bondedDevices.orEmpty().map { dev ->
                    val addr = dev.address.orEmpty()
                    PairedBtDevice(
                        name = dev.name ?: "Bluetooth-Gerät",
                        addressMasked = maskMac(addr),
                        address = addr,
                        bondStateLabel = when (dev.bondState) {
                            BluetoothDevice.BOND_BONDED -> "Gekoppelt"
                            BluetoothDevice.BOND_BONDING -> "Kopplung…"
                            else -> "Bereit"
                        },
                        rawDevice = dev
                    )
                }
            }.getOrDefault(emptyList())
        } else {
            emptyList()
        }
        return HardwarePairingStatus(
            hasBluetooth = adapter != null,
            isBluetoothEnabled = adapter?.isEnabled == true,
            hasPermission = perm,
            hasNfc = nfcAdapter != null,
            isNfcEnabled = nfcAdapter?.isEnabled == true,
            pairedDevices = paired
        )
    }

    fun encodePairingToken(payload: CyberPairingPayload): String {
        val core = JSONObject().apply {
            put("magic", PAIRING_MAGIC)
            put("name", payload.name.trim())
            put("phone", payload.phoneNumber.trim())
            put("pub", payload.publicKeyBase64)
            put("fp", payload.fingerprint)
            put("ts", payload.timestamp)
            if (payload.ownerUid.isNotBlank()) put("uid", payload.ownerUid)
        }
        val raw = core.toString()
        val integrity = sha256Short(raw)
        val wrapped = JSONObject().apply {
            put("payload", raw)
            put("sig", integrity)
        }.toString()
        return "cyberpair://" + Base64.encodeToString(
            wrapped.toByteArray(StandardCharsets.UTF_8),
            Base64.NO_WRAP or Base64.URL_SAFE
        )
    }

    fun decodePairingToken(rawToken: String): CyberPairingPayload {
        val cleaned = rawToken.trim().removePrefix("cyberpair://")
        val decoded = String(
            Base64.decode(cleaned, Base64.NO_WRAP or Base64.URL_SAFE),
            StandardCharsets.UTF_8
        )
        val wrapped = JSONObject(decoded)
        val payloadStr = wrapped.getString("payload")
        val sig = wrapped.getString("sig")
        require(sha256Short(payloadStr) == sig) { "Pairing-Integrität (SHA-256) ungültig." }
        val json = JSONObject(payloadStr)
        require(json.optString("magic") == PAIRING_MAGIC) { "Kein gültiges Cyber-Pairing-Token." }
        return CyberPairingPayload(
            name = json.getString("name"),
            phoneNumber = json.optString("phone", ""),
            publicKeyBase64 = json.getString("pub"),
            fingerprint = json.getString("fp"),
            timestamp = json.optLong("ts", System.currentTimeMillis()),
            ownerUid = json.optString("uid", "")
        )
    }

    // --- Real Bluetooth RFCOMM Pairing ---

    @SuppressLint("MissingPermission")
    fun sendPairingTokenOverBluetooth(device: BluetoothDevice, token: String): Result<String> = runCatching {
        require(hasBluetoothPermission()) { "Bluetooth-Berechtigung fehlt." }
        val adapter = bluetoothAdapter ?: throw IllegalStateException("Kein Bluetooth-Adapter verfügbar.")
        require(adapter.isEnabled) { "Bitte Bluetooth aktivieren." }
        runCatching { adapter.cancelDiscovery() }
        val socket: BluetoothSocket = device.createRfcommSocketToServiceRecord(PAIRING_RFCOMM_UUID)
        socket.use { s ->
            s.connect()
            val out = DataOutputStream(s.outputStream)
            val bytes = token.toByteArray(StandardCharsets.UTF_8)
            out.writeInt(bytes.size)
            out.write(bytes)
            out.flush()
            val reply = DataInputStream(s.inputStream)
            val ackLen = reply.readInt()
            if (ackLen in 1..65_536) {
                val ackBuf = ByteArray(ackLen)
                reply.readFully(ackBuf)
                String(ackBuf, StandardCharsets.UTF_8)
            } else {
                ""
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun listenForPairingToken(ownReplyToken: String, timeoutMs: Int = 30_000): Result<String> = runCatching {
        require(hasBluetoothPermission()) { "Bluetooth-Berechtigung fehlt." }
        val adapter = bluetoothAdapter ?: throw IllegalStateException("Kein Bluetooth-Adapter verfügbar.")
        require(adapter.isEnabled) { "Bitte Bluetooth aktivieren." }
        cancelPairingServer()
        val server = adapter.listenUsingRfcommWithServiceRecord("CyberOS Pairing", PAIRING_RFCOMM_UUID)
        activePairingServer = server
        try {
            val socket = server.accept(timeoutMs)
                ?: throw IllegalStateException("Zeitüberschreitung beim Warten auf ein Cyber-OS-Gerät.")
            socket.use { s ->
                val input = DataInputStream(s.inputStream)
                val len = input.readInt()
                require(len in 1..65_536) { "Ungültige Pairing-Paketgröße ($len)." }
                val buf = ByteArray(len)
                input.readFully(buf)
                val received = String(buf, StandardCharsets.UTF_8)

                // Immediately return our own signed pairing token so pairing is bidirectional!
                val out = DataOutputStream(s.outputStream)
                val replyBytes = ownReplyToken.toByteArray(StandardCharsets.UTF_8)
                out.writeInt(replyBytes.size)
                out.write(replyBytes)
                out.flush()
                received
            }
        } finally {
            cancelPairingServer()
        }
    }

    fun cancelPairingServer() {
        runCatching { activePairingServer?.close() }
        activePairingServer = null
    }

    // --- Real Bluetooth RFCOMM Migration ("Cyber To New Cyber") ---

    @SuppressLint("MissingPermission")
    fun sendMigrationBundleOverBluetooth(device: BluetoothDevice, envelopeJson: String): Result<Int> = runCatching {
        require(hasBluetoothPermission()) { "Bluetooth-Berechtigung fehlt." }
        val adapter = bluetoothAdapter ?: throw IllegalStateException("Kein Bluetooth-Adapter verfügbar.")
        require(adapter.isEnabled) { "Bitte Bluetooth aktivieren." }
        val bytes = envelopeJson.toByteArray(StandardCharsets.UTF_8)
        require(bytes.size <= MAX_TRANSFER_BYTES) { "Archiv überschreitet das 20-MB-Bluetooth-Limit." }
        runCatching { adapter.cancelDiscovery() }
        val socket = device.createRfcommSocketToServiceRecord(MIGRATION_RFCOMM_UUID)
        socket.use { s ->
            s.connect()
            val out = DataOutputStream(s.outputStream)
            out.writeInt(bytes.size)
            out.write(bytes)
            out.flush()
            bytes.size
        }
    }

    @SuppressLint("MissingPermission")
    fun listenForMigrationBundle(timeoutMs: Int = 60_000): Result<String> = runCatching {
        require(hasBluetoothPermission()) { "Bluetooth-Berechtigung fehlt." }
        val adapter = bluetoothAdapter ?: throw IllegalStateException("Kein Bluetooth-Adapter verfügbar.")
        require(adapter.isEnabled) { "Bitte Bluetooth aktivieren." }
        cancelMigrationServer()
        val server = adapter.listenUsingRfcommWithServiceRecord("CyberOS Migration", MIGRATION_RFCOMM_UUID)
        activeMigrationServer = server
        try {
            val socket = server.accept(timeoutMs)
                ?: throw IllegalStateException("Zeitüberschreitung beim Warten auf die Gegenstelle.")
            socket.use { s ->
                val input = DataInputStream(s.inputStream)
                val len = input.readInt()
                require(len in 1..MAX_TRANSFER_BYTES) { "Ungültige Backup-Größe ($len Bytes)." }
                val buf = ByteArray(len)
                input.readFully(buf)
                String(buf, StandardCharsets.UTF_8)
            }
        } finally {
            cancelMigrationServer()
        }
    }

    fun cancelMigrationServer() {
        runCatching { activeMigrationServer?.close() }
        activeMigrationServer = null
    }

    // --- Real NFC Tag Read/Write Helpers ---

    fun extractTokenFromTag(tag: Tag): String? {
        val ndef = Ndef.get(tag) ?: return null
        return runCatching {
            ndef.connect()
            val msg = ndef.ndefMessage ?: return@runCatching null
            extractTokenFromNdefMessage(msg)
        }.also {
            runCatching { ndef.close() }
        }.getOrNull()
    }

    fun extractTokenFromIntent(intent: Intent?): String? {
        if (intent == null) return null
        val rawMsgs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableArrayExtra(NfcAdapter.EXTRA_NDEF_MESSAGES, NdefMessage::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableArrayExtra(NfcAdapter.EXTRA_NDEF_MESSAGES)
        } ?: return null
        for (raw in rawMsgs) {
            val msg = raw as? NdefMessage ?: continue
            val token = extractTokenFromNdefMessage(msg)
            if (!token.isNullOrBlank()) return token
        }
        return null
    }

    fun writeTokenToTag(tag: Tag, token: String): Result<Unit> = runCatching {
        val ndef = Ndef.get(tag) ?: throw IllegalStateException("NFC-Tag unterstützt kein NDEF.")
        ndef.connect()
        try {
            require(ndef.isWritable) { "NFC-Tag ist schreibgeschützt." }
            val record = NdefRecord.createUri(token)
            val msg = NdefMessage(arrayOf(record))
            require(msg.toByteArray().size <= ndef.maxSize) { "NFC-Tag zu klein (${ndef.maxSize} Bytes)." }
            ndef.writeNdefMessage(msg)
        } finally {
            runCatching { ndef.close() }
        }
    }

    private fun extractTokenFromNdefMessage(msg: NdefMessage): String? {
        for (rec in msg.records) {
            val uri = rec.toUri()?.toString()
            if (uri != null && uri.startsWith("cyberpair://")) return uri
            val payloadText = runCatching { String(rec.payload, StandardCharsets.UTF_8) }.getOrNull()
            if (payloadText != null) {
                val idx = payloadText.indexOf("cyberpair://")
                if (idx >= 0) return payloadText.substring(idx).trim()
            }
        }
        return null
    }

    private fun maskMac(mac: String): String {
        val parts = mac.split(":")
        return if (parts.size == 6) "${parts[0]}:${parts[1]}:**:**:${parts[4]}:${parts[5]}" else "BT-Gerät"
    }

    private fun sha256Short(input: String): String {
        val md = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(StandardCharsets.UTF_8))
        return md.take(12).joinToString("") { "%02x".format(it) }
    }
}
