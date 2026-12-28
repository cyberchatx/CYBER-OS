package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.db.ChatContactEntity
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun MessengerScreen(
    contacts: List<ChatContactEntity>,
    lastPreviews: Map<String, String>,
    deviceFingerprint: String,
    onSelectContact: (ChatContactEntity) -> Unit,
    onCreateContact: (name: String, role: String, peerPublicKeyBase64: String?) -> Unit,
    onImportEnvelope: (String) -> Unit,
    onOpenPairing: () -> Unit
) {
    var showCreateDialog by rememberSaveable { mutableStateOf(false) }
    var showImportDialog by rememberSaveable { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 860.dp)
                .testTag("messenger_contact_list"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "CyberCrypt Chat",
                            style = MaterialTheme.typography.headlineMedium,
                            color = CyberTextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "ECDH-P256 + AES-256-GCM • Zero-Metadata",
                            style = MaterialTheme.typography.labelSmall,
                            color = CyberEmerald
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        IconButton(
                            onClick = { showImportDialog = true },
                            modifier = Modifier.testTag("messenger_import_envelope_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Download,
                                contentDescription = "Chiffretext einfügen",
                                tint = CyberEmerald
                            )
                        }
                        IconButton(
                            onClick = onOpenPairing,
                            modifier = Modifier.testTag("messenger_open_pairing_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Bluetooth,
                                contentDescription = "Cyber Pairing öffnen",
                                tint = CyberCyan
                            )
                        }
                    }
                }
            }

            item {
                CyberGlassCard(highlighted = true, accentColor = CyberEmerald) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(CyberEmerald.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Lock, contentDescription = null, tint = CyberEmerald, modifier = Modifier.size(20.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Lokaler Geräteschlüssel aktiv",
                                style = MaterialTheme.typography.titleSmall,
                                color = CyberTextPrimary
                            )
                            Text(
                                text = "Fingerabdruck: $deviceFingerprint",
                                style = MaterialTheme.typography.labelSmall,
                                color = CyberCyan
                            )
                        }
                        CyberStatusPill(
                            label = "${contacts.count { it.isVerified }}/${contacts.size}",
                            accent = CyberEmerald
                        )
                    }
                }
            }

            if (contacts.isEmpty()) {
                item {
                    CyberGlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Noch keine E2EE-Kontakte",
                                style = MaterialTheme.typography.titleMedium,
                                color = CyberTextPrimary
                            )
                            Text(
                                text = "Verbinde dich per Bluetooth/NFC (Cyber Pairing), importiere ein empfangenes cybermsg://-Paket oder lege einen neuen Schlüssel-Kanal an.",
                                style = MaterialTheme.typography.bodySmall,
                                color = CyberTextSecondary
                            )
                            Button(
                                onClick = onOpenPairing,
                                colors = ButtonDefaults.buttonColors(containerColor = CyberCyan, contentColor = CyberVoid),
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("empty_open_pairing_button")
                            ) {
                                Icon(Icons.Rounded.Bluetooth, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Cyber Pairing (BT / NFC)", fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = { showImportDialog = true },
                                border = BorderStroke(1.dp, CyberEmerald.copy(alpha = 0.6f)),
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("empty_import_msg_button")
                            ) {
                                Icon(Icons.Rounded.Download, contentDescription = null, tint = CyberEmerald, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Chiffretext einfügen (cybermsg://)", color = CyberEmerald)
                            }
                        }
                    }
                }
            }

            items(contacts, key = { it.id }) { contact ->
                val accent = Color(contact.accentHex)
                val preview = lastPreviews[contact.id] ?: "Noch keine Nachrichten – Kanal bereit."
                CyberGlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("contact_card_${contact.id}"),
                    onClick = { onSelectContact(contact) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(50.dp)
                                .clip(CircleShape)
                                .background(accent.copy(alpha = 0.18f))
                                .border(1.5.dp, accent.copy(alpha = 0.6f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = contact.name.take(2).uppercase(),
                                style = MaterialTheme.typography.titleMedium,
                                color = accent,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = contact.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = CyberTextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Icon(
                                        imageVector = if (contact.isVerified) Icons.Rounded.VerifiedUser else Icons.Rounded.Shield,
                                        contentDescription = if (contact.isVerified) "Verifiziert" else "Nicht verifiziert",
                                        tint = if (contact.isVerified) CyberEmerald else CyberAmber,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Text(
                                    text = formatShortTime(contact.lastTimestamp),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CyberTextMuted
                                )
                            }
                            Text(
                                text = preview,
                                style = MaterialTheme.typography.bodySmall,
                                color = CyberTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "FP ${contact.shortFingerprint.take(11)}…",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CyberTextMuted
                                )
                                if (contact.unreadCount > 0) {
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(CyberCyan)
                                            .padding(horizontal = 7.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = contact.unreadCount.toString(),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = CyberVoid,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(78.dp)) }
        }

        FloatingActionButton(
            onClick = { showCreateDialog = true },
            containerColor = CyberCyan,
            contentColor = CyberVoid,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 20.dp, bottom = 20.dp)
                .testTag("add_contact_fab")
        ) {
            Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.cd_add_contact))
        }
    }

    if (showCreateDialog) {
        var name by rememberSaveable { mutableStateOf("") }
        var role by rememberSaveable { mutableStateOf("") }
        var pubKey by rememberSaveable { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            containerColor = CyberSurface,
            title = {
                Text("Neuer verschlüsselter Kanal", color = CyberTextPrimary)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Lege einen Kanal mit optionalem öffentlichem Partner-Schlüssel (EC-P256 Base64) an oder kopple direkt per Cyber Pairing.",
                        style = MaterialTheme.typography.bodySmall,
                        color = CyberTextSecondary
                    )
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Name oder Alias") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("new_contact_name_input"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = CyberCyan,
                            unfocusedBorderColor = CyberBorder,
                            focusedTextColor = CyberTextPrimary,
                            unfocusedTextColor = CyberTextPrimary
                        )
                    )
                    OutlinedTextField(
                        value = role,
                        onValueChange = { role = it },
                        label = { Text("Kanal-Beschreibung (optional)") },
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
                        value = pubKey,
                        onValueChange = { pubKey = it },
                        label = { Text("Öffentlicher Partner-Schlüssel (optional, Base64)") },
                        minLines = 2,
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth().testTag("new_contact_pubkey_input"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = CyberEmerald,
                            unfocusedBorderColor = CyberBorder,
                            focusedTextColor = CyberTextPrimary,
                            unfocusedTextColor = CyberTextPrimary
                        )
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (name.isNotBlank()) {
                            onCreateContact(name, role, pubKey.trim().ifBlank { null })
                            showCreateDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CyberCyan, contentColor = CyberVoid),
                    modifier = Modifier.testTag("confirm_create_contact_button")
                ) {
                    Text("Schlüssel erzeugen", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) {
                    Text("Abbrechen", color = CyberTextSecondary)
                }
            }
        )
    }

    if (showImportDialog) {
        var rawEnvelope by rememberSaveable { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showImportDialog = false },
            containerColor = CyberSurface,
            title = { Text("Chiffretext einfügen", color = CyberTextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Füge ein empfangenes cybermsg://-Paket ein, um es lokal per ECDH-P256 zu entschlüsseln.",
                        style = MaterialTheme.typography.bodySmall,
                        color = CyberTextSecondary
                    )
                    OutlinedTextField(
                        value = rawEnvelope,
                        onValueChange = { rawEnvelope = it },
                        label = { Text("cybermsg://…") },
                        minLines = 3,
                        maxLines = 6,
                        modifier = Modifier.fillMaxWidth().testTag("messenger_import_envelope_input"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = CyberEmerald,
                            unfocusedBorderColor = CyberBorder,
                            focusedTextColor = CyberTextPrimary,
                            unfocusedTextColor = CyberTextPrimary
                        )
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (rawEnvelope.isNotBlank()) {
                            onImportEnvelope(rawEnvelope)
                            showImportDialog = false
                        }
                    },
                    enabled = rawEnvelope.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = CyberEmerald, contentColor = CyberVoid),
                    modifier = Modifier.testTag("messenger_confirm_import_envelope")
                ) {
                    Text("Entschlüsseln", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showImportDialog = false }) {
                    Text("Abbrechen", color = CyberTextSecondary)
                }
            }
        )
    }
}

private fun formatShortTime(ts: Long): String =
    SimpleDateFormat("HH:mm", Locale.GERMAN).format(Date(ts))
