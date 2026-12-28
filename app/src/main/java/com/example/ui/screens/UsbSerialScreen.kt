package com.example.ui.screens

import android.content.Intent
import android.hardware.usb.UsbDevice
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Cable
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.crypto.CyberTransferCrypto
import com.example.data.hardware.UsbDeviceSummary
import com.example.data.hardware.UsbReceiveResult
import com.example.data.hardware.UsbTransferResult
import com.example.ui.components.CyberGlassCard
import com.example.ui.components.CyberStatusPill
import com.example.ui.theme.CyberAmber
import com.example.ui.theme.CyberBorder
import com.example.ui.theme.CyberCard
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.CyberEmerald
import com.example.ui.theme.CyberSurface
import com.example.ui.theme.CyberTextMuted
import com.example.ui.theme.CyberTextPrimary
import com.example.ui.theme.CyberTextSecondary
import com.example.ui.theme.CyberVoid
import kotlinx.coroutines.launch
import java.nio.charset.StandardCharsets

@Composable
fun UsbSerialScreen(
    isUsbHostSupported: Boolean,
    usbDevices: List<UsbDeviceSummary>,
    onBack: () -> Unit,
    onRefreshDevices: () -> Unit,
    onRequestPermission: (UsbDevice) -> Unit,
    onSealFile: suspend (bytes: ByteArray, fileName: String, mimeType: String, pin: String) -> Result<CyberTransferCrypto.SealedEnvelopeInfo>,
    onUnsealFile: suspend (envelopeJson: String, pin: String) -> Result<CyberTransferCrypto.UnsealedEnvelope>,
    onSendOverUsb: suspend (device: UsbDevice, envelopeJson: String) -> UsbTransferResult,
    onReceiveOverUsb: suspend (device: UsbDevice) -> UsbReceiveResult,
    onNotify: (String) -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var mode by rememberSaveable { mutableIntStateOf(0) } // 0 = Verschlüsseln & Senden, 1 = Entschlüsseln
    var pin by rememberSaveable { mutableStateOf("") }
    var selectedFileName by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedFileBytes by remember { mutableStateOf<ByteArray?>(null) }
    var selectedMime by rememberSaveable { mutableStateOf("application/octet-stream") }
    var sealedEnvelope by remember { mutableStateOf<CyberTransferCrypto.SealedEnvelopeInfo?>(null) }
    var unsealedResult by remember { mutableStateOf<CyberTransferCrypto.UnsealedEnvelope?>(null) }
    var statusText by rememberSaveable { mutableStateOf<String?>(null) }

    val pickPlainFileLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                val resolver = context.contentResolver
                val name = resolver.query(uri, null, null, null, null)?.use { c ->
                    val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (c.moveToFirst() && idx >= 0) c.getString(idx) else null
                } ?: "datei.bin"
                val bytes = resolver.openInputStream(uri)?.use { it.readBytes() } ?: ByteArray(0)
                if (bytes.size > 15_000_000) {
                    onNotify("Datei ist größer als 15 MB.")
                } else {
                    selectedFileName = name
                    selectedFileBytes = bytes
                    selectedMime = resolver.getType(uri) ?: "application/octet-stream"
                    sealedEnvelope = null
                    statusText = "Bereit: $name (${bytes.size} Bytes)"
                }
            }.onFailure { onNotify("Datei konnte nicht gelesen werden.") }
        }
    }

    val saveEncryptedLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        val env = sealedEnvelope
        if (uri != null && env != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(env.envelopeJson.toByteArray(StandardCharsets.UTF_8))
                }
                statusText = "Verschlüsseltes .cyberenc gespeichert (SHA-256 ${env.sha256Hex.take(12)}…)"
                onNotify("Verschlüsselte Datei erfolgreich gespeichert.")
            }.onFailure { onNotify("Speichern fehlgeschlagen.") }
        }
    }

    val pickEncryptedLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                val text = context.contentResolver.openInputStream(uri)?.use {
                    it.readBytes().toString(StandardCharsets.UTF_8)
                } ?: ""
                if (pin.length < 4) {
                    onNotify("Bitte zuerst die Transfer-PIN (min. 4 Zeichen) eingeben.")
                } else {
                    scope.launch {
                        onUnsealFile(text, pin)
                            .onSuccess { res ->
                                unsealedResult = res
                                statusText = "Erfolgreich entschlüsselt: ${res.fileName} (${res.dataBytes.size} Bytes)"
                                onNotify("Datei entschlüsselt & SHA-256 geprüft.")
                            }
                            .onFailure { err ->
                                statusText = err.localizedMessage ?: "Entschlüsselung fehlgeschlagen."
                                onNotify(statusText!!)
                            }
                    }
                }
            }.onFailure { onNotify("Archiv konnte nicht gelesen werden.") }
        }
    }

    val saveDecryptedLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri: Uri? ->
        val res = unsealedResult
        if (uri != null && res != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { it.write(res.dataBytes) }
                onNotify("${res.fileName} gespeichert.")
            }.onFailure { onNotify("Speichern fehlgeschlagen.") }
        }
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(modifier = Modifier.fillMaxSize().widthIn(max = 860.dp)) {
            Surface(color = CyberSurface, border = BorderStroke(1.dp, CyberBorder)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("usb_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.cd_back), tint = CyberTextPrimary)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Serial-USB Transfer", style = MaterialTheme.typography.titleLarge, color = CyberTextPrimary)
                        Text("Verschlüsselte Übertragung • AES-256-GCM", style = MaterialTheme.typography.labelSmall, color = CyberCyan)
                    }
                    IconButton(onClick = onRefreshDevices, modifier = Modifier.testTag("usb_refresh_button")) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "USB-Geräte neu scannen", tint = CyberCyan)
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        listOf("Verschlüsseln & Senden", "Entschlüsseln").forEachIndexed { idx, label ->
                            SegmentedButton(
                                selected = mode == idx,
                                onClick = { mode = idx },
                                shape = SegmentedButtonDefaults.itemShape(idx, 2),
                                colors = SegmentedButtonDefaults.colors(
                                    activeContainerColor = CyberCyan.copy(alpha = 0.2f),
                                    activeContentColor = CyberCyan,
                                    inactiveContainerColor = CyberCard,
                                    inactiveContentColor = CyberTextSecondary
                                )
                            ) {
                                Text(label, style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }

                // Transfer PIN input
                item {
                    CyberGlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Rounded.Lock, contentDescription = null, tint = CyberEmerald, modifier = Modifier.size(18.dp))
                                Text("Transfer-Schlüssel (PBKDF2 + AES-256-GCM)", style = MaterialTheme.typography.titleSmall, color = CyberTextPrimary)
                            }
                            OutlinedTextField(
                                value = pin,
                                onValueChange = { pin = it },
                                modifier = Modifier.fillMaxWidth().testTag("usb_pin_input"),
                                label = { Text("Passwort oder PIN (min. 4 Zeichen)") },
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = CyberCyan,
                                    unfocusedBorderColor = CyberBorder,
                                    focusedTextColor = CyberTextPrimary,
                                    unfocusedTextColor = CyberTextPrimary
                                )
                            )
                        }
                    }
                }

                if (mode == 0) {
                    item {
                        CyberGlassCard(highlighted = sealedEnvelope != null, accentColor = CyberEmerald) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("1. Datei auswählen & verschlüsseln", style = MaterialTheme.typography.titleMedium, color = CyberTextPrimary)
                                OutlinedButton(
                                    onClick = { pickPlainFileLauncher.launch(arrayOf("*/*")) },
                                    border = BorderStroke(1.dp, CyberCyan.copy(alpha = 0.6f)),
                                    modifier = Modifier.fillMaxWidth().height(48.dp)
                                ) {
                                    Icon(Icons.Rounded.AttachFile, contentDescription = null, tint = CyberCyan)
                                    Spacer(Modifier.width(8.dp))
                                    Text(selectedFileName ?: "Datei auswählen (Dokument-Picker)", color = CyberCyan)
                                }

                                if (selectedFileBytes != null) {
                                    Button(
                                        onClick = {
                                            if (pin.length < 4) {
                                                onNotify("Bitte eine PIN mit mindestens 4 Zeichen eingeben.")
                                                return@Button
                                            }
                                            scope.launch {
                                                onSealFile(selectedFileBytes!!, selectedFileName ?: "datei.bin", selectedMime, pin)
                                                    .onSuccess { env ->
                                                        sealedEnvelope = env
                                                        statusText = "Verschlüsselt! SHA-256: ${env.sha256Hex.take(16).uppercase()}…"
                                                        onNotify("Datei sicher mit AES-256-GCM verschlüsselt.")
                                                    }
                                                    .onFailure { onNotify(it.localizedMessage ?: "Fehler") }
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = CyberEmerald, contentColor = CyberVoid),
                                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("usb_encrypt_button")
                                    ) {
                                        Icon(Icons.Rounded.Lock, contentDescription = null)
                                        Spacer(Modifier.width(8.dp))
                                        Text("Mit AES-256-GCM verschlüsseln", fontWeight = FontWeight.Bold)
                                    }
                                }

                                if (sealedEnvelope != null) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Button(
                                            onClick = { saveEncryptedLauncher.launch("${selectedFileName ?: "datei"}.cyberenc") },
                                            colors = ButtonDefaults.buttonColors(containerColor = CyberCyan, contentColor = CyberVoid),
                                            modifier = Modifier.weight(1f).height(48.dp)
                                        ) {
                                            Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Speichern", fontWeight = FontWeight.Bold)
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                                    type = "text/plain"
                                                    putExtra(Intent.EXTRA_TEXT, sealedEnvelope!!.envelopeJson)
                                                    putExtra(Intent.EXTRA_SUBJECT, "${selectedFileName}.cyberenc")
                                                }
                                                context.startActivity(Intent.createChooser(sendIntent, "Verschlüsselte Datei teilen"))
                                            },
                                            border = BorderStroke(1.dp, CyberBorder),
                                            modifier = Modifier.weight(1f).height(48.dp)
                                        ) {
                                            Text("Teilen", color = CyberTextPrimary)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Attached Real USB Devices
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Angeschlossene Serial-USB-Geräte", style = MaterialTheme.typography.titleMedium, color = CyberTextPrimary)
                            CyberStatusPill(
                                label = if (isUsbHostSupported) "USB-HOST BEREIT" else "NICHT VERFÜGBAR",
                                accent = if (isUsbHostSupported) CyberEmerald else CyberAmber
                            )
                        }
                    }

                    if (usbDevices.isEmpty()) {
                        item {
                            CyberGlassCard(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Icon(Icons.Rounded.Cable, contentDescription = null, tint = CyberTextMuted)
                                        Text("Kein USB-Gerät erkannt", style = MaterialTheme.typography.titleSmall, color = CyberTextPrimary)
                                    }
                                    Text(
                                        "Verbinde ein Serial-USB-Adapterkabel oder externes USB-Laufwerk per OTG und tippe oben auf Aktualisieren. Ohne direktes Serial-Kabel kannst du die .cyberenc-Datei über „Speichern“ sicher ablegen.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = CyberTextSecondary
                                    )
                                }
                            }
                        }
                    } else {
                        items(usbDevices, key = { it.deviceName }) { dev ->
                            CyberGlassCard(highlighted = dev.hasBulkOutEndpoint, accentColor = CyberCyan) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Icon(Icons.Rounded.Usb, contentDescription = null, tint = CyberCyan)
                                            Column {
                                                Text(dev.product, style = MaterialTheme.typography.titleSmall, color = CyberTextPrimary)
                                                Text(
                                                    "${dev.manufacturer} • VID:%04X PID:%04X".format(dev.vendorId, dev.productId),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = CyberTextMuted
                                                )
                                            }
                                        }
                                        CyberStatusPill(
                                            label = if (dev.hasPermission) "FREI" else "RECHT?",
                                            accent = if (dev.hasPermission) CyberEmerald else CyberAmber
                                        )
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (!dev.hasPermission) {
                                            OutlinedButton(
                                                onClick = { onRequestPermission(dev.rawDevice) },
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Text("USB freigeben", color = CyberCyan)
                                            }
                                        }
                                        Button(
                                            onClick = {
                                                val env = sealedEnvelope
                                                if (env == null) {
                                                    onNotify("Bitte zuerst eine Datei verschlüsseln.")
                                                    return@Button
                                                }
                                                scope.launch {
                                                    when (val res = onSendOverUsb(dev.rawDevice, env.envelopeJson)) {
                                                        is UsbTransferResult.Success -> {
                                                            statusText = "${res.bytesTransferred} verschlüsselte Bytes an ${res.deviceLabel} gesendet."
                                                            onNotify("Serial-USB Transfer abgeschlossen!")
                                                        }
                                                        is UsbTransferResult.Failure -> {
                                                            statusText = res.reason
                                                            onNotify(res.reason)
                                                        }
                                                    }
                                                }
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = CyberEmerald, contentColor = CyberVoid),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text("Über Serial-USB senden", fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    item {
                        CyberGlassCard(highlighted = unsealedResult != null, accentColor = CyberEmerald) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(".cyberenc-Datei öffnen & entschlüsseln", style = MaterialTheme.typography.titleMedium, color = CyberTextPrimary)
                                Text(
                                    "Gib oben die passende Transfer-PIN ein und wähle die empfangene verschlüsselte Datei aus.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = CyberTextSecondary
                                )
                                Button(
                                    onClick = { pickEncryptedLauncher.launch(arrayOf("*/*")) },
                                    colors = ButtonDefaults.buttonColors(containerColor = CyberCyan, contentColor = CyberVoid),
                                    modifier = Modifier.fillMaxWidth().height(48.dp)
                                ) {
                                    Icon(Icons.Rounded.LockOpen, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text(".cyberenc auswählen & entschlüsseln", fontWeight = FontWeight.Bold)
                                }
                                if (unsealedResult != null) {
                                    Button(
                                        onClick = { saveDecryptedLauncher.launch(unsealedResult!!.fileName) },
                                        colors = ButtonDefaults.buttonColors(containerColor = CyberEmerald, contentColor = CyberVoid),
                                        modifier = Modifier.fillMaxWidth().height(48.dp)
                                    ) {
                                        Icon(Icons.Rounded.Save, contentDescription = null)
                                        Spacer(Modifier.width(8.dp))
                                        Text("${unsealedResult!!.fileName} speichern", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }

                    val inCapable = usbDevices.filter { it.hasBulkInEndpoint }
                    if (inCapable.isNotEmpty()) {
                        item {
                            Text(
                                "Direkt per Serial-USB empfangen (Bulk IN)",
                                style = MaterialTheme.typography.titleMedium,
                                color = CyberTextPrimary
                            )
                        }
                        items(inCapable, key = { "rx_" + it.deviceName }) { dev ->
                            CyberGlassCard(highlighted = true, accentColor = CyberCyan) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(dev.product, style = MaterialTheme.typography.titleSmall, color = CyberTextPrimary)
                                    Text(
                                        "${dev.manufacturer} • VID:%04X PID:%04X".format(dev.vendorId, dev.productId),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = CyberTextMuted
                                    )
                                    Button(
                                        onClick = {
                                            if (pin.length < 4) {
                                                onNotify("Bitte zuerst die Transfer-PIN (min. 4 Zeichen) eingeben.")
                                                return@Button
                                            }
                                            scope.launch {
                                                when (val rx = onReceiveOverUsb(dev.rawDevice)) {
                                                    is UsbReceiveResult.Success -> {
                                                        val json = rx.data.toString(StandardCharsets.UTF_8)
                                                        onUnsealFile(json, pin)
                                                            .onSuccess { unsealed ->
                                                                unsealedResult = unsealed
                                                                statusText = "Per Serial-USB empfangen & entschlüsselt: ${unsealed.fileName} (${unsealed.dataBytes.size} Bytes)"
                                                                onNotify("Empfangene USB-Daten entschlüsselt!")
                                                            }
                                                            .onFailure { err ->
                                                                statusText = "Empfangen (${rx.data.size} B), aber Entschlüsselung fehlgeschlagen: ${err.localizedMessage}"
                                                                onNotify(statusText!!)
                                                            }
                                                    }
                                                    is UsbReceiveResult.Failure -> {
                                                        statusText = rx.reason
                                                        onNotify(rx.reason)
                                                    }
                                                }
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = CyberCyan, contentColor = CyberVoid),
                                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("usb_receive_button")
                                    ) {
                                        Icon(Icons.Rounded.Usb, contentDescription = null)
                                        Spacer(Modifier.width(8.dp))
                                        Text("Über Serial-USB empfangen", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }

                if (!statusText.isNullOrBlank()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = CyberCyan.copy(alpha = 0.1f),
                            border = BorderStroke(1.dp, CyberCyan.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(statusText!!, style = MaterialTheme.typography.labelSmall, color = CyberCyan, modifier = Modifier.padding(12.dp))
                        }
                    }
                }
            }
        }
    }
}
