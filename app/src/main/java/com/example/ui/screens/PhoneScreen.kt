package com.example.ui.screens

import android.Manifest
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Dialpad
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SimCard
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.db.CallLogEntity
import com.example.data.db.ChatContactEntity
import com.example.data.hardware.SimSlotInfo
import com.example.data.hardware.TelephonyStatus
import com.example.ui.components.CyberGlassCard
import com.example.ui.components.CyberStatusPill
import com.example.ui.theme.CyberAmber
import com.example.ui.theme.CyberBorder
import com.example.ui.theme.CyberCard
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.CyberEmerald
import com.example.ui.theme.CyberRed
import com.example.ui.theme.CyberSurface
import com.example.ui.theme.CyberTextMuted
import com.example.ui.theme.CyberTextPrimary
import com.example.ui.theme.CyberTextSecondary
import com.example.ui.theme.CyberVoid
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val DIAL_ROWS = listOf(
    listOf("1" to "", "2" to "ABC", "3" to "DEF"),
    listOf("4" to "GHI", "5" to "JKL", "6" to "MNO"),
    listOf("7" to "PQRS", "8" to "TUV", "9" to "WXYZ"),
    listOf("*" to "", "0" to "+", "#" to "")
)

@Composable
fun PhoneScreen(
    status: TelephonyStatus,
    callLogs: List<CallLogEntity>,
    contacts: List<ChatContactEntity>,
    contactPhones: Map<String, String>,
    initialNumber: String = "",
    onBack: () -> Unit,
    onRefreshStatus: () -> Unit,
    onPlaceCall: (number: String, displayName: String, simSlot: SimSlotInfo?) -> Unit,
    onOpenDialer: (number: String, displayName: String) -> Unit,
    onSaveContactPhone: (contactId: String, phone: String) -> Unit,
    onDeleteCallLog: (Long) -> Unit,
    onClearCallLogs: () -> Unit,
    onNotify: (String) -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    var activeTab by rememberSaveable { mutableIntStateOf(0) } // 0 = Wahlfeld, 1 = Verlauf, 2 = Kontakte
    var number by rememberSaveable(initialNumber) { mutableStateOf(initialNumber) }
    var selectedSimIndex by rememberSaveable { mutableIntStateOf(0) }
    var editPhoneContact by remember { mutableStateOf<ChatContactEntity?>(null) }

    val selectedSim = status.sims.getOrNull(selectedSimIndex.coerceIn(0, (status.sims.size - 1).coerceAtLeast(0)))

    val phonePermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        onRefreshStatus()
        if (grants[Manifest.permission.CALL_PHONE] == true) {
            onNotify("Direktanruf-Berechtigung für SIM aktiviert.")
        }
    }

    val callPermAndDialLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        onRefreshStatus()
        val target = number.trim()
        if (target.isNotEmpty()) {
            if (granted) {
                onPlaceCall(target, resolveName(target, contacts, contactPhones), selectedSim)
            } else {
                onOpenDialer(target, resolveName(target, contacts, contactPhones))
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(modifier = Modifier.fillMaxSize().widthIn(max = 860.dp)) {
            // Header
            Surface(color = CyberSurface, border = BorderStroke(1.dp, CyberBorder)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("phone_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.cd_back), tint = CyberTextPrimary)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("CyberFon (SIM)", style = MaterialTheme.typography.titleLarge, color = CyberTextPrimary)
                        Text(
                            text = "${status.operatorName} • ${status.networkTypeLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (status.isSimReady) CyberEmerald else CyberAmber
                        )
                    }
                    IconButton(onClick = onRefreshStatus, modifier = Modifier.testTag("phone_refresh_button")) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "SIM-Status aktualisieren", tint = CyberCyan)
                    }
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Live SIM / Carrier Status Card
                CyberGlassCard(
                    highlighted = status.isSimReady && !status.isAirplaneMode,
                    accentColor = if (status.isSimReady && !status.isAirplaneMode) CyberEmerald else CyberAmber
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(
                                    Icons.Rounded.SimCard,
                                    contentDescription = null,
                                    tint = if (status.isSimReady) CyberEmerald else CyberAmber,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column {
                                    Text(
                                        text = status.simStateLabel,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = CyberTextPrimary
                                    )
                                    Text(
                                        text = if (status.hasTelephonyFeature) {
                                            "Mobilfunkanbieter: ${status.operatorName} (${status.networkTypeLabel})"
                                        } else {
                                            "Dieses Gerät hat kein Mobilfunkmodem – System-Dialer bleibt verfügbar."
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = CyberTextSecondary
                                    )
                                }
                            }
                            CyberStatusPill(
                                label = if (status.isSimReady) "SIM OK" else "PRÜFEN",
                                accent = if (status.isSimReady) CyberEmerald else CyberAmber
                            )
                        }

                        if (!status.hasPhoneStatePermission || !status.hasCallPermission) {
                            OutlinedButton(
                                onClick = {
                                    phonePermLauncher.launch(
                                        arrayOf(
                                            Manifest.permission.READ_PHONE_STATE,
                                            Manifest.permission.CALL_PHONE
                                        )
                                    )
                                },
                                border = BorderStroke(1.dp, CyberCyan.copy(alpha = 0.6f)),
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("phone_grant_permissions_button")
                            ) {
                                Icon(Icons.Rounded.SimCard, contentDescription = null, tint = CyberCyan, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("SIM-Erkennung & Direktanruf erlauben", color = CyberCyan)
                            }
                        }

                        if (status.sims.size >= 2) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(status.sims.size) { idx ->
                                    val sim = status.sims[idx]
                                    FilterChip(
                                        selected = selectedSimIndex == idx,
                                        onClick = { selectedSimIndex = idx },
                                        label = { Text("SIM ${sim.slotIndex + 1}: ${sim.carrierName}") },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = CyberEmerald.copy(alpha = 0.2f),
                                            selectedLabelColor = CyberEmerald
                                        )
                                    )
                                }
                            }
                        }
                    }
                }

                // Segmented Navigation: Wahlfeld / Verlauf / Kontakte
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    listOf("Wahlfeld", "Verlauf", "Kontakte").forEachIndexed { idx, label ->
                        SegmentedButton(
                            selected = activeTab == idx,
                            onClick = { activeTab = idx },
                            shape = SegmentedButtonDefaults.itemShape(idx, 3),
                            colors = SegmentedButtonDefaults.colors(
                                activeContainerColor = CyberEmerald.copy(alpha = 0.2f),
                                activeContentColor = CyberEmerald,
                                inactiveContainerColor = CyberCard,
                                inactiveContentColor = CyberTextSecondary
                            ),
                            modifier = Modifier.testTag("phone_tab_$label")
                        ) {
                            Text(label, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }

                when (activeTab) {
                    0 -> {
                        // Number display
                        CyberGlassCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (number.isBlank()) "Nummer eingeben…" else number,
                                    style = MaterialTheme.typography.headlineMedium.copy(
                                        letterSpacing = 1.2.sp
                                    ),
                                    color = if (number.isBlank()) CyberTextMuted else CyberTextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = {
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                        val clip = cm?.primaryClip?.getItemAt(0)?.text?.toString().orEmpty()
                                        val cleaned = clip.filter { it.isDigit() || it == '+' || it == '*' || it == '#' }
                                        if (cleaned.isNotEmpty()) {
                                            number = cleaned
                                        } else {
                                            onNotify("Keine Telefonnummer in der Zwischenablage.")
                                        }
                                    }
                                ) {
                                    Icon(Icons.Rounded.ContentPaste, contentDescription = "Nummer einfügen", tint = CyberCyan)
                                }
                                IconButton(
                                    onClick = { if (number.isNotEmpty()) number = number.dropLast(1) },
                                    modifier = Modifier.testTag("phone_backspace_button")
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Rounded.Backspace,
                                        contentDescription = stringResource(R.string.cd_backspace),
                                        tint = CyberTextSecondary
                                    )
                                }
                            }
                        }

                        // Dialpad
                        Column(
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically)
                        ) {
                            DIAL_ROWS.forEach { row ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    row.forEach { (digit, letters) ->
                                        Surface(
                                            onClick = { number += digit },
                                            shape = RoundedCornerShape(18.dp),
                                            color = CyberCard,
                                            border = BorderStroke(1.dp, CyberBorder),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(62.dp)
                                                .testTag("dial_key_$digit")
                                        ) {
                                            Column(
                                                modifier = Modifier.fillMaxSize(),
                                                verticalArrangement = Arrangement.Center,
                                                horizontalAlignment = Alignment.CenterHorizontally
                                            ) {
                                                Text(
                                                    text = digit,
                                                    style = MaterialTheme.typography.headlineSmall,
                                                    color = CyberTextPrimary,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                if (letters.isNotEmpty()) {
                                                    Text(
                                                        text = letters,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = CyberTextMuted,
                                                        textAlign = TextAlign.Center
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            // Plus helper + Call buttons
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedButton(
                                    onClick = { if (!number.contains("+")) number = "+$number" },
                                    border = BorderStroke(1.dp, CyberBorder),
                                    modifier = Modifier.height(54.dp)
                                ) {
                                    Text("+", color = CyberCyan, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                                }
                                Button(
                                    onClick = {
                                        val target = number.trim()
                                        if (target.isEmpty()) {
                                            onNotify("Bitte zuerst eine Rufnummer eingeben.")
                                        } else if (status.hasCallPermission) {
                                            onPlaceCall(target, resolveName(target, contacts, contactPhones), selectedSim)
                                        } else {
                                            callPermAndDialLauncher.launch(Manifest.permission.CALL_PHONE)
                                        }
                                    },
                                    enabled = number.isNotBlank(),
                                    colors = ButtonDefaults.buttonColors(containerColor = CyberEmerald, contentColor = CyberVoid),
                                    modifier = Modifier.weight(1f).height(54.dp).testTag("phone_call_sim_button")
                                ) {
                                    Icon(Icons.Rounded.Call, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Über SIM anrufen", fontWeight = FontWeight.Bold)
                                }
                                OutlinedButton(
                                    onClick = {
                                        val target = number.trim()
                                        if (target.isEmpty()) {
                                            onNotify("Bitte zuerst eine Rufnummer eingeben.")
                                        } else {
                                            onOpenDialer(target, resolveName(target, contacts, contactPhones))
                                        }
                                    },
                                    enabled = number.isNotBlank(),
                                    border = BorderStroke(1.dp, CyberCyan.copy(alpha = 0.6f)),
                                    modifier = Modifier.height(54.dp).testTag("phone_open_dialer_button")
                                ) {
                                    Icon(Icons.Rounded.Dialpad, contentDescription = "System-Dialer öffnen", tint = CyberCyan)
                                }
                            }
                        }
                    }

                    1 -> {
                        // Local Call Log (Room DB, zero READ_CALL_LOG permission)
                        if (callLogs.isNotEmpty()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Lokaler CyberFon-Verlauf (${callLogs.size})", style = MaterialTheme.typography.titleSmall, color = CyberTextPrimary)
                                TextButton(onClick = onClearCallLogs) {
                                    Text("Alles löschen", color = CyberAmber)
                                }
                            }
                        }
                        LazyColumn(
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            contentPadding = PaddingValues(vertical = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (callLogs.isEmpty()) {
                                item {
                                    CyberGlassCard(modifier = Modifier.fillMaxWidth()) {
                                        Column(
                                            modifier = Modifier.fillMaxWidth().padding(20.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(Icons.Rounded.History, contentDescription = null, tint = CyberTextMuted, modifier = Modifier.size(30.dp))
                                            Text("Noch keine Anrufe gestartet", style = MaterialTheme.typography.titleSmall, color = CyberTextPrimary)
                                            Text(
                                                "Jeder über CyberFon gestartete SIM-Anruf wird ausschließlich lokal hier gespeichert.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = CyberTextSecondary,
                                                textAlign = TextAlign.Center
                                            )
                                        }
                                    }
                                }
                            } else {
                                items(callLogs, key = { it.id }) { entry ->
                                    CyberGlassCard(
                                        modifier = Modifier.fillMaxWidth(),
                                        onClick = {
                                            number = entry.phoneNumber
                                            activeTab = 0
                                        }
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(40.dp)
                                                    .clip(CircleShape)
                                                    .background(CyberEmerald.copy(alpha = 0.14f)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(Icons.Rounded.Call, contentDescription = null, tint = CyberEmerald, modifier = Modifier.size(20.dp))
                                            }
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(entry.displayName, style = MaterialTheme.typography.titleSmall, color = CyberTextPrimary)
                                                Text(
                                                    "${entry.phoneNumber} • ${entry.mode} • ${entry.simLabel}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = CyberCyan
                                                )
                                                Text(
                                                    SimpleDateFormat("dd.MM. HH:mm", Locale.GERMAN).format(Date(entry.timestamp)),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = CyberTextMuted
                                                )
                                            }
                                            IconButton(
                                                onClick = {
                                                    if (status.hasCallPermission) {
                                                        onPlaceCall(entry.phoneNumber, entry.displayName, selectedSim)
                                                    } else {
                                                        number = entry.phoneNumber
                                                        callPermAndDialLauncher.launch(Manifest.permission.CALL_PHONE)
                                                    }
                                                }
                                            ) {
                                                Icon(Icons.Rounded.Call, contentDescription = "Erneut anrufen", tint = CyberEmerald)
                                            }
                                            IconButton(onClick = { onDeleteCallLog(entry.id) }) {
                                                Icon(Icons.Rounded.DeleteOutline, contentDescription = stringResource(R.string.cd_delete), tint = CyberRed)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    2 -> {
                        // Cyber OS Contacts with Phone Numbers (zero READ_CONTACTS permission)
                        LazyColumn(
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            contentPadding = PaddingValues(vertical = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (contacts.isEmpty()) {
                                item {
                                    CyberGlassCard(modifier = Modifier.fillMaxWidth()) {
                                        Column(
                                            modifier = Modifier.fillMaxWidth().padding(20.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(Icons.Rounded.Person, contentDescription = null, tint = CyberTextMuted, modifier = Modifier.size(30.dp))
                                            Text("Keine Cyber-OS-Kontakte vorhanden", style = MaterialTheme.typography.titleSmall, color = CyberTextPrimary)
                                            Text(
                                                "Kopple Geräte per Cyber Pairing (BT/NFC) oder lege Kontakte im Messenger an – ihre Rufnummern erscheinen hier für direkte SIM-Anrufe.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = CyberTextSecondary,
                                                textAlign = TextAlign.Center
                                            )
                                        }
                                    }
                                }
                            } else {
                                items(contacts, key = { it.id }) { contact ->
                                    val phone = contactPhones[contact.id].orEmpty()
                                    CyberGlassCard(modifier = Modifier.fillMaxWidth()) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(contact.name, style = MaterialTheme.typography.titleSmall, color = CyberTextPrimary)
                                                Text(
                                                    text = if (phone.isNotBlank()) phone else "Noch keine Rufnummer hinterlegt",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (phone.isNotBlank()) CyberEmerald else CyberTextMuted
                                                )
                                            }
                                            IconButton(onClick = { editPhoneContact = contact }) {
                                                Icon(Icons.Rounded.Edit, contentDescription = "Nummer bearbeiten", tint = CyberCyan)
                                            }
                                            if (phone.isNotBlank()) {
                                                IconButton(
                                                    onClick = {
                                                        if (status.hasCallPermission) {
                                                            onPlaceCall(phone, contact.name, selectedSim)
                                                        } else {
                                                            number = phone
                                                            callPermAndDialLauncher.launch(Manifest.permission.CALL_PHONE)
                                                        }
                                                    }
                                                ) {
                                                    Icon(Icons.Rounded.Call, contentDescription = "Über SIM anrufen", tint = CyberEmerald)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    editPhoneContact?.let { contact ->
        var phoneDraft by rememberSaveable(contact.id) { mutableStateOf(contactPhones[contact.id].orEmpty()) }
        AlertDialog(
            onDismissRequest = { editPhoneContact = null },
            containerColor = CyberSurface,
            title = { Text("Rufnummer für ${contact.name}", color = CyberTextPrimary) },
            text = {
                OutlinedTextField(
                    value = phoneDraft,
                    onValueChange = { phoneDraft = it },
                    label = { Text("Telefonnummer (z. B. +49…)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CyberEmerald,
                        unfocusedBorderColor = CyberBorder,
                        focusedTextColor = CyberTextPrimary,
                        unfocusedTextColor = CyberTextPrimary
                    )
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSaveContactPhone(contact.id, phoneDraft.trim())
                        editPhoneContact = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CyberEmerald, contentColor = CyberVoid)
                ) {
                    Text("Speichern", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { editPhoneContact = null }) {
                    Text("Abbrechen", color = CyberTextSecondary)
                }
            }
        )
    }
}

private fun resolveName(number: String, contacts: List<ChatContactEntity>, phones: Map<String, String>): String {
    val norm = number.filter { it.isDigit() }
    val match = contacts.firstOrNull { c ->
        val p = phones[c.id].orEmpty().filter { it.isDigit() }
        p.isNotEmpty() && p == norm
    }
    return match?.name ?: number
}
