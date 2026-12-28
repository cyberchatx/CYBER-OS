package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.db.ChatContactEntity
import com.example.data.repository.DecryptedMessage
import com.example.ui.components.CyberStatusPill
import com.example.ui.components.SafetyFingerprintMatrix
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

@Composable
fun ChatDetailScreen(
    contact: ChatContactEntity,
    messages: List<DecryptedMessage>,
    showCiphertext: Boolean,
    deviceFingerprint: String,
    peerCloudUid: String,
    peerPhoneNumber: String = "",
    onCallPeer: (String) -> Unit = {},
    onBack: () -> Unit,
    onToggleCiphertext: () -> Unit,
    onSendMessage: (text: String, burnSeconds: Int) -> Unit,
    onExportEnvelope: (DecryptedMessage) -> String,
    onImportEnvelope: (String) -> Unit,
    onToggleVerified: () -> Unit,
    onDeleteMessage: (Long) -> Unit,
    onClearConversation: () -> Unit,
    onDeleteContact: () -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    var draft by rememberSaveable { mutableStateOf("") }
    var burnSeconds by rememberSaveable { mutableIntStateOf(0) }
    var showVerifyDialog by remember { mutableStateOf(false) }
    var showImportDialog by remember { mutableStateOf(false) }
    var inspectedMessage by remember { mutableStateOf<DecryptedMessage?>(null) }
    var showMenu by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val hasCloudRelay = peerCloudUid.isNotBlank()

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 860.dp)
        ) {
            // Header
            Surface(
                color = CyberSurface,
                border = BorderStroke(1.dp, CyberBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("chat_back_button")) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                            tint = CyberTextPrimary
                        )
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { showVerifyDialog = true }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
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
                                contentDescription = null,
                                tint = if (contact.isVerified) CyberEmerald else CyberAmber,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Text(
                            text = if (contact.isVerified) "E2EE verifiziert • ECDH-P256" else "Tippe zur Safety-Number-Prüfung",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (contact.isVerified) CyberEmerald else CyberAmber,
                            maxLines = 1
                        )
                    }
                    if (peerPhoneNumber.isNotBlank()) {
                        IconButton(
                            onClick = { onCallPeer(peerPhoneNumber) },
                            modifier = Modifier.testTag("chat_call_peer_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Call,
                                contentDescription = stringResource(R.string.cd_call_contact),
                                tint = CyberEmerald
                            )
                        }
                    }
                    IconButton(
                        onClick = onToggleCiphertext,
                        modifier = Modifier.testTag("toggle_cipher_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Code,
                            contentDescription = stringResource(R.string.cd_toggle_cipher),
                            tint = if (showCiphertext) CyberCyan else CyberTextSecondary
                        )
                    }
                    IconButton(
                        onClick = { showVerifyDialog = true },
                        modifier = Modifier.testTag("verify_key_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.VerifiedUser,
                            contentDescription = stringResource(R.string.cd_verify_key),
                            tint = if (contact.isVerified) CyberEmerald else CyberTextSecondary
                        )
                    }
                    Box {
                        IconButton(onClick = { showMenu = true }) {
                            Icon(Icons.Rounded.MoreVert, contentDescription = "Optionen", tint = CyberTextSecondary)
                        }
                        DropdownMenu(
                            expanded = showMenu,
                            onDismissRequest = { showMenu = false },
                            containerColor = CyberCard
                        ) {
                            DropdownMenuItem(
                                text = { Text("Chiffretext empfangen", color = CyberTextPrimary) },
                                leadingIcon = { Icon(Icons.Rounded.Download, contentDescription = null, tint = CyberCyan) },
                                onClick = {
                                    showMenu = false
                                    showImportDialog = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Verlauf löschen", color = CyberTextPrimary) },
                                leadingIcon = { Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = CyberAmber) },
                                onClick = {
                                    showMenu = false
                                    onClearConversation()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Kontakt & Schlüssel entfernen", color = CyberRed) },
                                leadingIcon = { Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = CyberRed) },
                                onClick = {
                                    showMenu = false
                                    onDeleteContact()
                                }
                            )
                        }
                    }
                }
            }

            // Cipher inspection notice pill
            if (showCiphertext) {
                Surface(
                    color = CyberCyan.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, CyberCyan.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "CIPHER-INSPEKTOR AKTIV: Zeigt echten AES-256-GCM Chiffretext aus der lokalen Datenbank.",
                        style = MaterialTheme.typography.labelSmall,
                        color = CyberCyan,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                    )
                }
            }

            // Message List
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp),
                contentPadding = PaddingValues(vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        CyberStatusPill(
                            label = if (hasCloudRelay) "Cloud-E2EE aktiv • ECDH-P256" else "Offline-Kanal (cybermsg://) • ECDH-P256",
                            accent = if (hasCloudRelay) CyberEmerald else CyberCyan
                        )
                    }
                }

                items(messages, key = { it.entity.id }) { msg ->
                    EncryptedMessageBubble(
                        message = msg,
                        showCiphertext = showCiphertext,
                        onInspect = { inspectedMessage = msg }
                    )
                }
            }

            // Composer
            Surface(
                color = CyberSurface,
                border = BorderStroke(1.dp, CyberBorder)
            ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            onClick = {
                                burnSeconds = when (burnSeconds) {
                                    0 -> 30
                                    30 -> 300
                                    else -> 0
                                }
                            },
                            shape = RoundedCornerShape(50),
                            color = if (burnSeconds > 0) CyberAmber.copy(alpha = 0.16f) else Color.Transparent,
                            border = BorderStroke(1.dp, if (burnSeconds > 0) CyberAmber.copy(alpha = 0.5f) else CyberBorder),
                            modifier = Modifier.testTag("burn_timer_chip")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.Timer,
                                    contentDescription = null,
                                    tint = if (burnSeconds > 0) CyberAmber else CyberTextMuted,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = when (burnSeconds) {
                                        30 -> "Auto-Löschung: 30s"
                                        300 -> "Auto-Löschung: 5m"
                                        else -> "Auto-Löschung: Aus"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (burnSeconds > 0) CyberAmber else CyberTextSecondary
                                )
                            }
                        }
                        TextButton(
                            onClick = { showImportDialog = true },
                            modifier = Modifier.testTag("import_envelope_button")
                        ) {
                            Text("Chiffretext empfangen", style = MaterialTheme.typography.labelLarge, color = CyberCyan)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = draft,
                            onValueChange = { draft = it },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("chat_message_input"),
                            placeholder = {
                                Text("Verschlüsselte Nachricht…", color = CyberTextMuted, style = MaterialTheme.typography.bodyMedium)
                            },
                            shape = RoundedCornerShape(18.dp),
                            maxLines = 3,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = CyberEmerald,
                                unfocusedBorderColor = CyberBorder,
                                focusedContainerColor = CyberVoid,
                                unfocusedContainerColor = CyberVoid,
                                focusedTextColor = CyberTextPrimary,
                                unfocusedTextColor = CyberTextPrimary
                            )
                        )
                        Surface(
                            onClick = {
                                if (draft.isNotBlank()) {
                                    onSendMessage(draft, burnSeconds)
                                    draft = ""
                                }
                            },
                            enabled = draft.isNotBlank(),
                            shape = CircleShape,
                            color = if (draft.isNotBlank()) CyberEmerald else CyberCard,
                            modifier = Modifier
                                .size(50.dp)
                                .testTag("chat_send_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Send,
                                    contentDescription = stringResource(R.string.cd_send),
                                    tint = if (draft.isNotBlank()) CyberVoid else CyberTextMuted
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showVerifyDialog) {
        AlertDialog(
            onDismissRequest = { showVerifyDialog = false },
            containerColor = CyberSurface,
            title = {
                Text("Safety Number prüfen", color = CyberTextPrimary)
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SafetyFingerprintMatrix(
                        fingerprint = contact.safetyNumber,
                        accent = if (contact.isVerified) CyberEmerald else CyberCyan
                    )
                    Text(
                        text = contact.safetyNumber,
                        style = MaterialTheme.typography.labelMedium,
                        color = CyberCyan
                    )
                    Text(
                        text = "Gerät: $deviceFingerprint\nKontakt: ${contact.shortFingerprint}",
                        style = MaterialTheme.typography.labelSmall,
                        color = CyberTextSecondary
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onToggleVerified()
                        showVerifyDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (contact.isVerified) CyberCard else CyberEmerald,
                        contentColor = if (contact.isVerified) CyberTextPrimary else CyberVoid
                    ),
                    modifier = Modifier.testTag("confirm_verify_button")
                ) {
                    Text(if (contact.isVerified) "Status zurücksetzen" else "Als verifiziert markieren")
                }
            },
            dismissButton = {
                TextButton(onClick = { showVerifyDialog = false }) {
                    Text("Schließen", color = CyberTextSecondary)
                }
            }
        )
    }

    inspectedMessage?.let { msg ->
        AlertDialog(
            onDismissRequest = { inspectedMessage = null },
            containerColor = CyberSurface,
            title = { Text("Kryptografie-Inspektor", color = CyberTextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    CyberStatusPill(label = msg.entity.algorithm, accent = CyberEmerald)
                    Text("Klartext (entschlüsselt):", style = MaterialTheme.typography.labelSmall, color = CyberTextMuted)
                    Text(msg.plaintext, style = MaterialTheme.typography.bodySmall, color = CyberTextPrimary)
                    Spacer(Modifier.height(4.dp))
                    Text("Chiffretext (Base64 in Room):", style = MaterialTheme.typography.labelSmall, color = CyberTextMuted)
                    Text(msg.entity.cipherTextBase64, style = MaterialTheme.typography.labelSmall, color = CyberCyan)
                    Text("Nonce / IV (96-Bit):", style = MaterialTheme.typography.labelSmall, color = CyberTextMuted)
                    Text(msg.entity.ivBase64, style = MaterialTheme.typography.labelSmall, color = CyberEmerald)
                    Text("Schlüssel-Fingerabdruck: ${msg.entity.keyFingerprint}", style = MaterialTheme.typography.labelSmall, color = CyberTextSecondary)
                    Text(
                        text = if (hasCloudRelay) "Transport: Cloud-E2EE Relay (Chiffretext-only)" else "Transport: Offline-Kanal (cybermsg://)",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (hasCloudRelay) CyberEmerald else CyberCyan
                    )
                    OutlinedButton(
                        onClick = {
                            val envelope = onExportEnvelope(msg)
                            val share = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, envelope)
                                putExtra(Intent.EXTRA_SUBJECT, "Verschlüsselte Cyber-OS-Nachricht")
                            }
                            context.startActivity(Intent.createChooser(share, "Als cybermsg:// teilen"))
                        },
                        border = BorderStroke(1.dp, CyberCyan.copy(alpha = 0.55f)),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("share_envelope_button")
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, tint = CyberCyan, modifier = Modifier.size(16.dp))
                        Text("  Als cybermsg:// teilen", color = CyberCyan)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { inspectedMessage = null }) {
                    Text("Fertig", color = CyberCyan)
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = {
                        onDeleteMessage(msg.entity.id)
                        inspectedMessage = null
                    },
                    border = BorderStroke(1.dp, CyberRed.copy(alpha = 0.5f))
                ) {
                    Text("Löschen", color = CyberRed)
                }
            }
        )
    }

    if (showImportDialog) {
        var rawEnvelope by rememberSaveable { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showImportDialog = false },
            containerColor = CyberSurface,
            title = { Text("Chiffretext empfangen", color = CyberTextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Füge ein empfangenes cybermsg://-Paket ein. Es wird lokal per ECDH-P256 entschlüsselt und gespeichert.",
                        style = MaterialTheme.typography.bodySmall,
                        color = CyberTextSecondary
                    )
                    OutlinedTextField(
                        value = rawEnvelope,
                        onValueChange = { rawEnvelope = it },
                        label = { Text("cybermsg://…") },
                        minLines = 3,
                        maxLines = 6,
                        modifier = Modifier.fillMaxWidth().testTag("import_envelope_input"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = CyberCyan,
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
                    modifier = Modifier.testTag("confirm_import_envelope_button")
                ) {
                    Text("Entschlüsseln")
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

@Composable
private fun EncryptedMessageBubble(
    message: DecryptedMessage,
    showCiphertext: Boolean,
    onInspect: () -> Unit
) {
    val outgoing = message.entity.isOutgoing
    val bubbleColor = if (outgoing) CyberEmerald.copy(alpha = 0.16f) else CyberCard
    val borderColor = if (showCiphertext) CyberCyan.copy(alpha = 0.55f) else if (outgoing) CyberEmerald.copy(alpha = 0.45f) else CyberBorder

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (outgoing) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            onClick = onInspect,
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (outgoing) 18.dp else 4.dp,
                bottomEnd = if (outgoing) 4.dp else 18.dp
            ),
            color = bubbleColor,
            border = BorderStroke(1.dp, borderColor),
            modifier = Modifier.widthIn(max = 310.dp)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    text = if (showCiphertext) message.entity.cipherTextBase64 else message.plaintext,
                    style = if (showCiphertext) MaterialTheme.typography.labelSmall else MaterialTheme.typography.bodyMedium,
                    color = if (showCiphertext) CyberCyan else CyberTextPrimary
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = CyberEmerald,
                        modifier = Modifier.size(11.dp)
                    )
                    Text(
                        text = SimpleDateFormat("HH:mm", Locale.GERMAN).format(Date(message.entity.timestamp)),
                        style = MaterialTheme.typography.labelSmall,
                        color = CyberTextMuted
                    )
                    if (message.entity.burnAfterSeconds > 0) {
                        Icon(
                            imageVector = Icons.Rounded.Timer,
                            contentDescription = null,
                            tint = CyberAmber,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = "${message.entity.burnAfterSeconds}s",
                            style = MaterialTheme.typography.labelSmall,
                            color = CyberAmber
                        )
                    }
                }
            }
        }
    }
}
