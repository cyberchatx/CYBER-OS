package com.example.ui.screens

import android.Manifest
import android.bluetooth.BluetoothDevice
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Nfc
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.hardware.HardwarePairingStatus
import com.example.ui.components.CyberGlassCard
import com.example.ui.components.CyberStatusPill
import com.example.ui.theme.CyberAmber
import com.example.ui.theme.CyberBorder
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.CyberEmerald
import com.example.ui.theme.CyberSurface
import com.example.ui.theme.CyberTextMuted
import com.example.ui.theme.CyberTextPrimary
import com.example.ui.theme.CyberTextSecondary
import com.example.ui.theme.CyberVoid

@Composable
fun CyberPairingScreen(
    status: HardwarePairingStatus,
    ownName: String,
    ownPhone: String,
    pairingToken: String,
    deviceFingerprint: String,
    isBtListening: Boolean,
    isNfcWriteArmed: Boolean,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onSaveIdentity: (name: String, phone: String) -> Unit,
    onImportToken: (String) -> Unit,
    onToggleBtListening: () -> Unit,
    onSendOverBt: (BluetoothDevice) -> Unit,
    onArmNfcWrite: () -> Unit,
    onCancelNfcWrite: () -> Unit,
    onNotify: (String) -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    var nameInput by rememberSaveable(ownName) { mutableStateOf(ownName) }
    var phoneInput by rememberSaveable(ownPhone) { mutableStateOf(ownPhone) }
    var incomingToken by rememberSaveable { mutableStateOf("") }

    val btPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { onRefresh() }

    val pulse = rememberInfiniteTransition(label = "pair_radar")
    val ringProgress by pulse.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2200, easing = LinearEasing), RepeatMode.Restart),
        label = "ring"
    )

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(modifier = Modifier.fillMaxSize().widthIn(max = 860.dp)) {
            Surface(color = CyberSurface, border = BorderStroke(1.dp, CyberBorder)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("pairing_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.cd_back), tint = CyberTextPrimary)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Cyber Pairing", style = MaterialTheme.typography.titleLarge, color = CyberTextPrimary)
                        Text("Bluetooth & Tap-to-Pair • E2E-Schlüssel-Tausch", style = MaterialTheme.typography.labelSmall, color = CyberEmerald)
                    }
                    IconButton(onClick = onRefresh) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Status aktualisieren", tint = CyberCyan)
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Radar Visual + Hardware Chips
                item {
                    CyberGlassCard(highlighted = true, accentColor = CyberCyan) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(modifier = Modifier.size(136.dp), contentAlignment = Alignment.Center) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val maxR = size.minDimension / 2f
                                    drawCircle(color = CyberCyan.copy(alpha = 0.25f), radius = maxR * 0.45f, style = Stroke(2.dp.toPx()))
                                    drawCircle(
                                        color = CyberEmerald.copy(alpha = (1f - ringProgress) * 0.7f),
                                        radius = maxR * (0.35f + ringProgress * 0.65f),
                                        style = Stroke(2.5.dp.toPx())
                                    )
                                }
                                Icon(Icons.Rounded.Nfc, contentDescription = null, tint = CyberCyan, modifier = Modifier.size(44.dp))
                            }
                            Text("Geräte aneinanderhalten oder koppeln", style = MaterialTheme.typography.titleMedium, color = CyberTextPrimary)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                CyberStatusPill(
                                    label = if (status.isBluetoothEnabled) "BT AKTIV" else "BT AUS/FEHLT",
                                    accent = if (status.isBluetoothEnabled) CyberEmerald else CyberAmber
                                )
                                CyberStatusPill(
                                    label = if (status.isNfcEnabled) "NFC BEREIT" else if (status.hasNfc) "NFC AUS" else "KEIN NFC",
                                    accent = if (status.isNfcEnabled) CyberCyan else CyberAmber
                                )
                            }
                            if (!status.hasPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                OutlinedButton(
                                    onClick = {
                                        btPermissionLauncher.launch(
                                            arrayOf(
                                                Manifest.permission.BLUETOOTH_CONNECT,
                                                Manifest.permission.BLUETOOTH_SCAN
                                            )
                                        )
                                    },
                                    border = BorderStroke(1.dp, CyberCyan.copy(alpha = 0.6f))
                                ) {
                                    Icon(Icons.Rounded.Bluetooth, contentDescription = null, tint = CyberCyan)
                                    Spacer(Modifier.width(6.dp))
                                    Text("Bluetooth-Freigabe erteilen", color = CyberCyan)
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = onToggleBtListening,
                                    enabled = status.isBluetoothEnabled && status.hasPermission,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (isBtListening) CyberAmber else CyberEmerald,
                                        contentColor = CyberVoid
                                    ),
                                    modifier = Modifier.weight(1f).height(48.dp).testTag("pairing_bt_listen_button")
                                ) {
                                    Icon(Icons.Rounded.Bluetooth, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (isBtListening) "BT stoppen" else "BT-Empfang", fontWeight = FontWeight.Bold)
                                }
                                OutlinedButton(
                                    onClick = { if (isNfcWriteArmed) onCancelNfcWrite() else onArmNfcWrite() },
                                    enabled = status.isNfcEnabled,
                                    border = BorderStroke(1.dp, if (isNfcWriteArmed) CyberAmber else CyberCyan.copy(alpha = 0.6f)),
                                    modifier = Modifier.weight(1f).height(48.dp).testTag("pairing_nfc_write_button")
                                ) {
                                    Icon(
                                        Icons.Rounded.Nfc,
                                        contentDescription = null,
                                        tint = if (isNfcWriteArmed) CyberAmber else CyberCyan,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        if (isNfcWriteArmed) "Abbrechen" else "NFC-Tag",
                                        color = if (isNfcWriteArmed) CyberAmber else CyberCyan
                                    )
                                }
                            }
                            if (isNfcWriteArmed) {
                                Text(
                                    "Halte jetzt einen beschreibbaren NDEF-NFC-Tag an die Rückseite des Geräts…",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CyberAmber
                                )
                            } else if (isBtListening) {
                                Text(
                                    "Bluetooth RFCOMM-Empfang aktiv – Gegenstelle kann jetzt senden…",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CyberEmerald
                                )
                            }
                        }
                    }
                }

                // Own Pairing Identity (Name + Phone Number)
                item {
                    CyberGlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Eigene Nummer & ECDH-Karte teilen", style = MaterialTheme.typography.titleMedium, color = CyberTextPrimary)
                            OutlinedTextField(
                                value = nameInput,
                                onValueChange = { nameInput = it },
                                label = { Text("Anzeigename") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = CyberCyan,
                                    unfocusedBorderColor = CyberBorder,
                                    focusedTextColor = CyberTextPrimary,
                                    unfocusedTextColor = CyberTextPrimary
                                )
                            )
                            OutlinedTextField(
                                value = phoneInput,
                                onValueChange = { phoneInput = it },
                                label = { Text("Handynummer (optional)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("pairing_phone_input"),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = CyberEmerald,
                                    unfocusedBorderColor = CyberBorder,
                                    focusedTextColor = CyberTextPrimary,
                                    unfocusedTextColor = CyberTextPrimary
                                )
                            )
                            Button(
                                onClick = { onSaveIdentity(nameInput, phoneInput) },
                                colors = ButtonDefaults.buttonColors(containerColor = CyberCyan, contentColor = CyberVoid),
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) {
                                Text("Pairing-Token aktualisieren", fontWeight = FontWeight.Bold)
                            }
                            Text("Fingerabdruck: $deviceFingerprint", style = MaterialTheme.typography.labelSmall, color = CyberEmerald)
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                        cm?.setPrimaryClip(ClipData.newPlainText("CyberPairing", pairingToken))
                                        onNotify("Signiertes Pairing-Token kopiert.")
                                    },
                                    border = BorderStroke(1.dp, CyberBorder),
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) {
                                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, tint = CyberCyan, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Kopieren", color = CyberCyan)
                                }
                                Button(
                                    onClick = {
                                        val share = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_TEXT, pairingToken)
                                            putExtra(Intent.EXTRA_SUBJECT, "Cyber Pairing Visitenkarte")
                                        }
                                        context.startActivity(Intent.createChooser(share, "Per Bluetooth / NFC / Teilen senden"))
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = CyberEmerald, contentColor = CyberVoid),
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) {
                                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Teilen", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                // Import Partner Pairing Token
                item {
                    CyberGlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Partner-Token importieren", style = MaterialTheme.typography.titleMedium, color = CyberTextPrimary)
                            Text(
                                "Füge ein empfangenes cyberpair://-Token ein, um Telefonnummer und ECDH-P256-Schlüssel direkt als verifizierten Chat-Kontakt anzulegen.",
                                style = MaterialTheme.typography.bodySmall,
                                color = CyberTextSecondary
                            )
                            OutlinedTextField(
                                value = incomingToken,
                                onValueChange = { incomingToken = it },
                                label = { Text("cyberpair://…") },
                                minLines = 2,
                                maxLines = 4,
                                modifier = Modifier.fillMaxWidth().testTag("pairing_import_input"),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = CyberEmerald,
                                    unfocusedBorderColor = CyberBorder,
                                    focusedTextColor = CyberTextPrimary,
                                    unfocusedTextColor = CyberTextPrimary
                                )
                            )
                            Button(
                                onClick = {
                                    if (incomingToken.isNotBlank()) {
                                        onImportToken(incomingToken)
                                        incomingToken = ""
                                    }
                                },
                                enabled = incomingToken.isNotBlank(),
                                colors = ButtonDefaults.buttonColors(containerColor = CyberEmerald, contentColor = CyberVoid),
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) {
                                Icon(Icons.Rounded.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Kontakt sicher koppeln", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                // Bonded Bluetooth Devices
                item {
                    Text("Gekoppelte Bluetooth-Geräte (${status.pairedDevices.size})", style = MaterialTheme.typography.titleMedium, color = CyberTextPrimary)
                }
                if (status.pairedDevices.isEmpty()) {
                    item {
                        CyberGlassCard(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                if (!status.hasPermission) "Bitte Bluetooth-Berechtigung erlauben, um gekoppelte Geräte zu sehen."
                                else "Noch keine gekoppelten Bluetooth-Geräte gefunden.",
                                style = MaterialTheme.typography.bodySmall,
                                color = CyberTextSecondary,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                } else {
                    items(status.pairedDevices, key = { it.name + it.addressMasked }) { dev ->
                        CyberGlassCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(Icons.Rounded.Bluetooth, contentDescription = null, tint = CyberCyan)
                                    Column {
                                        Text(dev.name, style = MaterialTheme.typography.titleSmall, color = CyberTextPrimary)
                                        Text(dev.addressMasked, style = MaterialTheme.typography.labelSmall, color = CyberTextMuted)
                                    }
                                }
                                if (dev.rawDevice != null && status.isBluetoothEnabled) {
                                    Button(
                                        onClick = { onSendOverBt(dev.rawDevice) },
                                        colors = ButtonDefaults.buttonColors(containerColor = CyberCyan, contentColor = CyberVoid),
                                        modifier = Modifier.height(48.dp).testTag("pairing_send_bt_${dev.name}")
                                    ) {
                                        Text("Direkt senden", fontWeight = FontWeight.Bold)
                                    }
                                } else {
                                    CyberStatusPill(label = dev.bondStateLabel, accent = CyberEmerald)
                                }
                            }
                        }
                    }
                }

                item { Spacer(Modifier.height(16.dp)) }
            }
        }
    }
}
