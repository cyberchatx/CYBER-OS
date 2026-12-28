package com.example.ui.screens

import android.bluetooth.BluetoothDevice
import android.content.Intent
import android.net.Uri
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
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Cable
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.SyncAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import com.example.data.hardware.PairedBtDevice
import com.example.data.repository.CyberOsRepository
import com.example.ui.components.CyberGlassCard
import com.example.ui.components.CyberStatusPill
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
fun MigrationScreen(
    pairedDevices: List<PairedBtDevice>,
    isBtListening: Boolean,
    onBack: () -> Unit,
    onBuildBundle: suspend (pin: String) -> Result<Pair<CyberTransferCrypto.SealedEnvelopeInfo, CyberOsRepository.MigrationSummary>>,
    onRestoreBundle: suspend (envelopeJson: String, pin: String) -> Result<CyberOsRepository.MigrationSummary>,
    onSendOverBt: suspend (BluetoothDevice, String) -> Result<Int>,
    onToggleBtReceive: (pin: String, onDone: (Result<CyberOsRepository.MigrationSummary>) -> Unit) -> Unit,
    onNotify: (String) -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var mode by rememberSaveable { mutableIntStateOf(0) } // 0 = Export (Altes Handy), 1 = Import (Neues Handy)
    var pin by rememberSaveable { mutableStateOf("") }
    var isWorking by remember { mutableStateOf(false) }
    var generatedBundle by remember { mutableStateOf<CyberTransferCrypto.SealedEnvelopeInfo?>(null) }
    var exportSummary by remember { mutableStateOf<CyberOsRepository.MigrationSummary?>(null) }
    var importSummary by remember { mutableStateOf<CyberOsRepository.MigrationSummary?>(null) }

    val saveBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        val bundle = generatedBundle
        if (uri != null && bundle != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(bundle.envelopeJson.toByteArray(StandardCharsets.UTF_8))
                }
                onNotify("Verschlüsseltes Migration-Backup (.cyberbak) gespeichert!")
            }.onFailure { onNotify("Speichern fehlgeschlagen.") }
        }
    }

    val openBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            if (pin.length < 4) {
                onNotify("Bitte zuerst die Transfer-PIN (min. 4 Zeichen) eingeben.")
                return@rememberLauncherForActivityResult
            }
            isWorking = true
            scope.launch {
                runCatching {
                    val json = context.contentResolver.openInputStream(uri)?.use {
                        it.readBytes().toString(StandardCharsets.UTF_8)
                    } ?: throw IllegalStateException("Datei ist leer.")
                    onRestoreBundle(json, pin).getOrThrow()
                }.onSuccess { summary ->
                    importSummary = summary
                    onNotify("Alle Cyber-OS-Daten erfolgreich wiederhergestellt!")
                }.onFailure { err ->
                    onNotify(err.localizedMessage ?: "Import fehlgeschlagen.")
                }
                isWorking = false
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(modifier = Modifier.fillMaxSize().widthIn(max = 860.dp)) {
            Surface(color = CyberSurface, border = BorderStroke(1.dp, CyberBorder)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("migration_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.cd_back), tint = CyberTextPrimary)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Cyber To New Cyber", style = MaterialTheme.typography.titleLarge, color = CyberTextPrimary)
                        Text("Vollständige verschlüsselte Geräte-Migration", style = MaterialTheme.typography.labelSmall, color = CyberEmerald)
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    CyberGlassCard(highlighted = true, accentColor = CyberCyan) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(18.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Rounded.PhoneAndroid, contentDescription = null, tint = CyberCyan, modifier = Modifier.size(34.dp))
                                Text("Altes Gerät", style = MaterialTheme.typography.labelSmall, color = CyberTextSecondary)
                            }
                            Icon(Icons.Rounded.SyncAlt, contentDescription = null, tint = CyberEmerald, modifier = Modifier.size(30.dp))
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Rounded.PhoneAndroid, contentDescription = null, tint = CyberEmerald, modifier = Modifier.size(34.dp))
                                Text("Neues Gerät", style = MaterialTheme.typography.labelSmall, color = CyberEmerald)
                            }
                        }
                    }
                }

                item {
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        listOf("Altes Handy: Senden", "Neues Handy: Empfangen").forEachIndexed { idx, label ->
                            SegmentedButton(
                                selected = mode == idx,
                                onClick = { mode = idx },
                                shape = SegmentedButtonDefaults.itemShape(idx, 2),
                                colors = SegmentedButtonDefaults.colors(
                                    activeContainerColor = CyberEmerald.copy(alpha = 0.2f),
                                    activeContentColor = CyberEmerald,
                                    inactiveContainerColor = CyberCard,
                                    inactiveContentColor = CyberTextSecondary
                                )
                            ) {
                                Text(label, style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }

                item {
                    CyberGlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Rounded.Lock, contentDescription = null, tint = CyberEmerald, modifier = Modifier.size(18.dp))
                                Text("Migration-PIN (AES-256-GCM)", style = MaterialTheme.typography.titleSmall, color = CyberTextPrimary)
                            }
                            OutlinedTextField(
                                value = pin,
                                onValueChange = { pin = it },
                                label = { Text("Geheime Transfer-PIN (min. 4 Zeichen)") },
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                modifier = Modifier.fillMaxWidth().testTag("migration_pin_input"),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = CyberEmerald,
                                    unfocusedBorderColor = CyberBorder,
                                    focusedTextColor = CyberTextPrimary,
                                    unfocusedTextColor = CyberTextPrimary
                                )
                            )
                            Text(
                                "Überträgt Kontakte, verschlüsselte Nachrichten, Tresor-Notizen, Store-Apps, Firewall-Regeln, Schutzschalter und CORTEX-Verlauf – vollständig verschlüsselt.",
                                style = MaterialTheme.typography.bodySmall,
                                color = CyberTextSecondary
                            )
                        }
                    }
                }

                if (mode == 0) {
                    item {
                        Button(
                            onClick = {
                                if (pin.length < 4) {
                                    onNotify("Bitte eine Transfer-PIN (min. 4 Zeichen) festlegen.")
                                    return@Button
                                }
                                isWorking = true
                                scope.launch {
                                    onBuildBundle(pin)
                                        .onSuccess { (env, sum) ->
                                            generatedBundle = env
                                            exportSummary = sum
                                            onNotify("Migration-Archiv verschlüsselt erstellt!")
                                        }
                                        .onFailure { onNotify(it.localizedMessage ?: "Export fehlgeschlagen.") }
                                    isWorking = false
                                }
                            },
                            enabled = !isWorking,
                            colors = ButtonDefaults.buttonColors(containerColor = CyberCyan, contentColor = CyberVoid),
                            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("migration_build_bundle_button")
                        ) {
                            if (isWorking) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = CyberVoid)
                            } else {
                                Icon(Icons.Rounded.Lock, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Verschlüsseltes Backup erstellen", fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    if (generatedBundle != null && exportSummary != null) {
                        val s = exportSummary!!
                        item {
                            CyberGlassCard(highlighted = true, accentColor = CyberEmerald) {
                                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    CyberStatusPill(label = "BEREIT ZUR ÜBERTRAGUNG", accent = CyberEmerald)
                                    Text(
                                        "${s.contactsCount} Kontakte • ${s.messagesCount} Nachrichten • ${s.vaultNotesCount} Tresor-Notizen • ${s.appsCount} Apps",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = CyberTextPrimary
                                    )
                                    Text(
                                        "SHA-256: ${generatedBundle!!.sha256Hex.take(20).uppercase()}…",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = CyberCyan
                                    )
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Button(
                                            onClick = { saveBackupLauncher.launch("cyber_os_migration.cyberbak") },
                                            colors = ButtonDefaults.buttonColors(containerColor = CyberEmerald, contentColor = CyberVoid),
                                            modifier = Modifier.weight(1f).height(48.dp)
                                        ) {
                                            Icon(Icons.Rounded.Cable, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Kabel/USB", fontWeight = FontWeight.Bold)
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                val share = Intent(Intent.ACTION_SEND).apply {
                                                    type = "text/plain"
                                                    putExtra(Intent.EXTRA_TEXT, generatedBundle!!.envelopeJson)
                                                    putExtra(Intent.EXTRA_SUBJECT, "cyber_os_migration.cyberbak")
                                                }
                                                context.startActivity(Intent.createChooser(share, "Per Teilen senden"))
                                            },
                                            border = BorderStroke(1.dp, CyberCyan.copy(alpha = 0.6f)),
                                            modifier = Modifier.weight(1f).height(48.dp)
                                        ) {
                                            Icon(Icons.Rounded.Bluetooth, contentDescription = null, tint = CyberCyan, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Teilen", color = CyberCyan)
                                        }
                                    }
                                }
                            }
                        }

                        if (pairedDevices.any { it.rawDevice != null }) {
                            item {
                                Text(
                                    "Direkt per Bluetooth RFCOMM senden",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = CyberTextPrimary
                                )
                            }
                            items(pairedDevices.filter { it.rawDevice != null }, key = { it.address }) { dev ->
                                CyberGlassCard(modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            modifier = Modifier.weight(1f),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(Icons.Rounded.Bluetooth, contentDescription = null, tint = CyberCyan)
                                            Column {
                                                Text(dev.name, style = MaterialTheme.typography.titleSmall, color = CyberTextPrimary)
                                                Text(dev.addressMasked, style = MaterialTheme.typography.labelSmall, color = CyberTextMuted)
                                            }
                                        }
                                        Button(
                                            onClick = {
                                                val target = dev.rawDevice ?: return@Button
                                                val json = generatedBundle?.envelopeJson ?: return@Button
                                                isWorking = true
                                                scope.launch {
                                                    onSendOverBt(target, json)
                                                        .onSuccess { bytes ->
                                                            onNotify("$bytes verschlüsselte Bytes direkt an ${dev.name} übertragen!")
                                                        }
                                                        .onFailure { err ->
                                                            onNotify(err.localizedMessage ?: "Bluetooth-Transfer fehlgeschlagen.")
                                                        }
                                                    isWorking = false
                                                }
                                            },
                                            enabled = !isWorking,
                                            colors = ButtonDefaults.buttonColors(containerColor = CyberCyan, contentColor = CyberVoid),
                                            modifier = Modifier.height(48.dp)
                                        ) {
                                            Text("Senden", fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    item {
                        Button(
                            onClick = { openBackupLauncher.launch(arrayOf("*/*")) },
                            enabled = !isWorking,
                            colors = ButtonDefaults.buttonColors(containerColor = CyberEmerald, contentColor = CyberVoid),
                            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("migration_import_button")
                        ) {
                            if (isWorking) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = CyberVoid)
                            } else {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text(".cyberbak auswählen & wiederherstellen", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    item {
                        OutlinedButton(
                            onClick = {
                                if (!isBtListening && pin.length < 4) {
                                    onNotify("Bitte zuerst die Transfer-PIN (min. 4 Zeichen) eingeben.")
                                    return@OutlinedButton
                                }
                                onToggleBtReceive(pin) { res ->
                                    res.onSuccess { summary ->
                                        importSummary = summary
                                        onNotify("Bluetooth-Migration abgeschlossen!")
                                    }.onFailure { err ->
                                        onNotify(err.localizedMessage ?: "Bluetooth-Empfang fehlgeschlagen.")
                                    }
                                }
                            },
                            border = BorderStroke(1.dp, if (isBtListening) CyberCyan else CyberBorder),
                            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("migration_bt_receive_button")
                        ) {
                            Icon(Icons.Rounded.Bluetooth, contentDescription = null, tint = CyberCyan)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                if (isBtListening) "BT-Empfang läuft… (Abbrechen)" else "Direkt per Bluetooth empfangen",
                                color = CyberCyan,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    if (importSummary != null) {
                        val s = importSummary!!
                        item {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = CyberEmerald.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, CyberEmerald.copy(alpha = 0.5f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("Migration abgeschlossen!", style = MaterialTheme.typography.titleMedium, color = CyberEmerald)
                                    Text(
                                        "Wiederhergestellt: ${s.contactsCount} Kontakte, ${s.messagesCount} Nachrichten, ${s.vaultNotesCount} Notizen, ${s.appsCount} Apps, ${s.firewallRulesCount} Firewall-Regeln.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = CyberTextPrimary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
