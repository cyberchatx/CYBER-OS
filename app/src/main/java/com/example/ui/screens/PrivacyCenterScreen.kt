package com.example.ui.screens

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.crypto.CryptoSelfTestResult
import com.example.data.db.FirewallRuleEntity
import com.example.data.repository.DecryptedVaultNote
import com.example.data.system.DeviceTelemetry
import com.example.data.system.SystemAuditReport
import com.example.ui.components.CyberGlassCard
import com.example.ui.components.CyberLocalImage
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
import java.util.Locale

@Composable
fun PrivacyCenterScreen(
    privacyScore: Int,
    blockedTrackers: Int,
    firewallRules: List<FirewallRuleEntity>,
    vaultNotes: List<DecryptedVaultNote>,
    telemetry: DeviceTelemetry,
    auditReport: SystemAuditReport?,
    selfTestResult: CryptoSelfTestResult?,
    isRunningAudit: Boolean,
    deviceFingerprint: String,
    onUpdateRule: (FirewallRuleEntity) -> Unit,
    onRunAudit: () -> Unit,
    onRunSelfTest: () -> Unit,
    onAddVaultNote: (title: String, body: String, category: String) -> Unit,
    onDeleteVaultNote: (Long) -> Unit
) {
    var activeSubTab by rememberSaveable { mutableIntStateOf(0) }
    var showCipherVault by rememberSaveable { mutableStateOf(false) }
    var showAddNoteDialog by remember { mutableStateOf(false) }
    val subTabs = listOf("Firewall", "Tresor", "System")

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 860.dp)
                .testTag("privacy_center_list"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Hero Banner
            item {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = CyberSurface,
                    border = BorderStroke(1.dp, CyberEmerald.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(modifier = Modifier.fillMaxWidth().height(138.dp)) {
                        CyberLocalImage(
                            drawableRes = R.drawable.img_vault_shield,
                            contentDescription = stringResource(R.string.cd_vault_banner),
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(CyberVoid.copy(alpha = 0.9f), CyberVoid.copy(alpha = 0.4f))
                                    )
                                )
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(18.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                CyberStatusPill(label = "ZERO-TRUST SCHILD", accent = CyberEmerald)
                                Text(
                                    text = "Privatsphäre",
                                    style = MaterialTheme.typography.headlineLarge,
                                    color = CyberTextPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "$privacyScore% Schutz • $blockedTrackers Filter-Regeln aktiv",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = CyberTextSecondary
                                )
                            }
                            Button(
                                onClick = onRunAudit,
                                enabled = !isRunningAudit,
                                colors = ButtonDefaults.buttonColors(containerColor = CyberEmerald, contentColor = CyberVoid),
                                modifier = Modifier.testTag("run_privacy_audit_button")
                            ) {
                                if (isRunningAudit) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = CyberVoid)
                                } else {
                                    Icon(Icons.Rounded.VerifiedUser, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Audit", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }

            // Segmented tabs
            item {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    subTabs.forEachIndexed { index, label ->
                        SegmentedButton(
                            shape = SegmentedButtonDefaults.itemShape(index = index, count = subTabs.size),
                            selected = activeSubTab == index,
                            onClick = { activeSubTab = index },
                            colors = SegmentedButtonDefaults.colors(
                                activeContainerColor = CyberCyan.copy(alpha = 0.2f),
                                activeContentColor = CyberCyan,
                                inactiveContainerColor = CyberCard,
                                inactiveContentColor = CyberTextSecondary
                            ),
                            modifier = Modifier.testTag("privacy_tab_$label")
                        ) {
                            Text(label, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            when (activeSubTab) {
                0 -> {
                    items(firewallRules, key = { it.id }) { rule ->
                        FirewallRuleCard(rule = rule, onUpdateRule = onUpdateRule)
                    }
                }
                1 -> {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "AES-256-GCM Tresor-Notizen",
                                style = MaterialTheme.typography.titleMedium,
                                color = CyberTextPrimary
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                IconButton(
                                    onClick = { showCipherVault = !showCipherVault },
                                    modifier = Modifier.testTag("vault_cipher_toggle")
                                ) {
                                    Icon(
                                        Icons.Rounded.Code,
                                        contentDescription = stringResource(R.string.cd_toggle_cipher),
                                        tint = if (showCipherVault) CyberCyan else CyberTextSecondary
                                    )
                                }
                                IconButton(
                                    onClick = { showAddNoteDialog = true },
                                    modifier = Modifier.testTag("vault_add_note_button")
                                ) {
                                    Icon(
                                        Icons.Rounded.Add,
                                        contentDescription = stringResource(R.string.cd_add_note),
                                        tint = CyberEmerald
                                    )
                                }
                            }
                        }
                    }
                    if (vaultNotes.isEmpty()) {
                        item {
                            CyberGlassCard(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier.padding(24.dp).fillMaxWidth(),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Rounded.Lock, contentDescription = null, tint = CyberEmerald, modifier = Modifier.size(30.dp))
                                    Text("Dein Tresor ist leer", style = MaterialTheme.typography.titleMedium, color = CyberTextPrimary)
                                    Text("Speichere Passwörter, Recovery-Hinweise oder geheime Notizen lokal verschlüsselt.", style = MaterialTheme.typography.bodySmall, color = CyberTextSecondary)
                                }
                            }
                        }
                    } else {
                        items(vaultNotes, key = { it.entity.id }) { note ->
                            VaultNoteCard(
                                note = note,
                                showCiphertext = showCipherVault,
                                onDelete = { onDeleteVaultNote(note.entity.id) }
                            )
                        }
                    }
                }
                2 -> {
                    item {
                        SystemDiagnosticsSection(
                            telemetry = telemetry,
                            auditReport = auditReport,
                            deviceFingerprint = deviceFingerprint,
                            selfTestResult = selfTestResult,
                            onRunSelfTest = onRunSelfTest
                        )
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(18.dp)) }
        }
    }

    if (showAddNoteDialog) {
        var title by rememberSaveable { mutableStateOf("") }
        var body by rememberSaveable { mutableStateOf("") }
        var category by rememberSaveable { mutableStateOf("Sicherheit") }
        AlertDialog(
            onDismissRequest = { showAddNoteDialog = false },
            containerColor = CyberSurface,
            title = { Text("Neue Tresor-Notiz", color = CyberTextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Titel") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("vault_note_title_input"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = CyberEmerald,
                            unfocusedBorderColor = CyberBorder,
                            focusedTextColor = CyberTextPrimary,
                            unfocusedTextColor = CyberTextPrimary
                        )
                    )
                    OutlinedTextField(
                        value = body,
                        onValueChange = { body = it },
                        label = { Text("Verschlüsselter Inhalt") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth().testTag("vault_note_body_input"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = CyberEmerald,
                            unfocusedBorderColor = CyberBorder,
                            focusedTextColor = CyberTextPrimary,
                            unfocusedTextColor = CyberTextPrimary
                        )
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Sicherheit", "Netzwerk", "Privat").forEach { cat ->
                            FilterChip(
                                selected = category == cat,
                                onClick = { category = cat },
                                label = { Text(cat) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (title.isNotBlank() && body.isNotBlank()) {
                            onAddVaultNote(title, body, category)
                            showAddNoteDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CyberEmerald, contentColor = CyberVoid),
                    modifier = Modifier.testTag("vault_save_note_button")
                ) {
                    Text("Verschlüsseln & sichern", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddNoteDialog = false }) {
                    Text("Abbrechen", color = CyberTextSecondary)
                }
            }
        )
    }
}

@Composable
private fun FirewallRuleCard(
    rule: FirewallRuleEntity,
    onUpdateRule: (FirewallRuleEntity) -> Unit
) {
    CyberGlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(rule.moduleName, style = MaterialTheme.typography.titleMedium, color = CyberTextPrimary)
                    Text(
                        "${rule.moduleCategory} • ${if (rule.allowNetwork) "Netz erlaubt" else "Offline-Sandbox"}${if (rule.torRouting) " • Onion" else ""}",
                        style = MaterialTheme.typography.labelSmall,
                        color = CyberTextMuted
                    )
                }
                CyberStatusPill(
                    label = if (rule.blockTrackers) "ABGESCHIRMT" else "OFFEN",
                    accent = if (rule.blockTrackers) CyberEmerald else CyberAmber
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = rule.blockTrackers,
                    onClick = { onUpdateRule(rule.copy(blockTrackers = !rule.blockTrackers)) },
                    label = { Text("Tracker blocken", style = MaterialTheme.typography.labelSmall) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = CyberEmerald.copy(alpha = 0.18f),
                        selectedLabelColor = CyberEmerald
                    )
                )
                FilterChip(
                    selected = rule.torRouting,
                    onClick = { onUpdateRule(rule.copy(torRouting = !rule.torRouting)) },
                    label = { Text("Onion", style = MaterialTheme.typography.labelSmall) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = CyberCyan.copy(alpha = 0.18f),
                        selectedLabelColor = CyberCyan
                    )
                )
                FilterChip(
                    selected = !rule.allowNetwork,
                    onClick = { onUpdateRule(rule.copy(allowNetwork = !rule.allowNetwork)) },
                    label = { Text(if (rule.allowNetwork) "Netz: An" else "Offline", style = MaterialTheme.typography.labelSmall) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = CyberAmber.copy(alpha = 0.18f),
                        selectedLabelColor = CyberAmber
                    )
                )
            }
        }
    }
}

@Composable
private fun VaultNoteCard(
    note: DecryptedVaultNote,
    showCiphertext: Boolean,
    onDelete: () -> Unit
) {
    CyberGlassCard(highlighted = true, accentColor = if (showCiphertext) CyberCyan else CyberEmerald) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(note.entity.title, style = MaterialTheme.typography.titleMedium, color = CyberTextPrimary)
                    Text(
                        "${note.entity.category} • AES-256-GCM • FP ${note.entity.keyFingerprint.take(11)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = CyberEmerald
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = stringResource(R.string.cd_delete), tint = CyberRed)
                }
            }
            Text(
                text = if (showCiphertext) note.entity.cipherTextBase64 else note.content,
                style = if (showCiphertext) MaterialTheme.typography.labelSmall else MaterialTheme.typography.bodyMedium,
                color = if (showCiphertext) CyberCyan else CyberTextSecondary
            )
        }
    }
}

@Composable
private fun SystemDiagnosticsSection(
    telemetry: DeviceTelemetry,
    auditReport: SystemAuditReport?,
    deviceFingerprint: String,
    selfTestResult: CryptoSelfTestResult?,
    onRunSelfTest: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (auditReport != null) {
            CyberGlassCard(highlighted = true, accentColor = CyberCyan, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Live System-Audit", style = MaterialTheme.typography.titleMedium, color = CyberTextPrimary)
                        CyberStatusPill(
                            label = "${auditReport.passedCount}/${auditReport.totalCount} OK",
                            accent = if (auditReport.passedCount == auditReport.totalCount) CyberEmerald else CyberAmber
                        )
                    }
                    auditReport.findings.forEach { finding ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(finding.title, style = MaterialTheme.typography.bodySmall, color = CyberTextPrimary, fontWeight = FontWeight.SemiBold)
                                Text(finding.detail, style = MaterialTheme.typography.labelSmall, color = CyberTextSecondary)
                            }
                            Text(
                                text = if (finding.passed) "OK" else "PRÜFEN",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (finding.passed) CyberEmerald else CyberAmber,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        CyberGlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Shield, contentDescription = null, tint = CyberCyan)
                    Text("Plattform- & Host-Transparenz", style = MaterialTheme.typography.titleMedium, color = CyberTextPrimary)
                }
                DiagRow("Umgebung", "Cyber OS 4.2 (Android-Shell-Schicht)")
                DiagRow("Hardware", telemetry.deviceModel)
                DiagRow("CPU-Architektur", telemetry.cpuAbi)
                DiagRow(
                    "Host-API / Patch",
                    "API ${telemetry.hostApiLevel} • ${telemetry.securityPatch}" +
                        if (telemetry.securityPatchAgeDays >= 0) " (${telemetry.securityPatchAgeDays} T.)" else ""
                )
                DiagRow(
                    "Private DNS (DoT)",
                    if (telemetry.isPrivateDnsActive) telemetry.privateDnsServer.ifBlank { "Aktiv" } else "Inaktiv"
                )
                DiagRow("System-VPN", if (telemetry.isVpnActive) "Aktiv" else "Nicht erkannt (${telemetry.networkTransport})")
                DiagRow("Eigen-Traffic (UID)", "${telemetry.uidRxKb} KB↓ / ${telemetry.uidTxKb} KB↑")
                DiagRow("RAM belegt", "${telemetry.ramUsedMb} / ${telemetry.ramTotalMb} MB (${telemetry.ramPercent}%)")
                DiagRow("Speicher belegt", String.format(Locale.GERMAN, "%.1f / %.0f GB (%d%%)", telemetry.storageUsedGb, telemetry.storageTotalGb, telemetry.storagePercent))
                DiagRow("Akku", "${telemetry.batteryPercent}% • ${String.format(Locale.GERMAN, "%.1f °C", telemetry.batteryTempC)}")
                DiagRow("Schlüssel-ID", deviceFingerprint)
            }
        }

        CyberGlassCard(highlighted = true, accentColor = CyberEmerald, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Speed, contentDescription = null, tint = CyberEmerald)
                    Text("Kryptografie-Selbsttest (Live)", style = MaterialTheme.typography.titleMedium, color = CyberTextPrimary)
                }
                Text(
                    "Führt einen echten ECDH-P256-Schlüsselaustausch plus AES-256-GCM Ver- & Entschlüsselung auf diesem Gerät aus.",
                    style = MaterialTheme.typography.bodySmall,
                    color = CyberTextSecondary
                )
                if (selfTestResult != null) {
                    CyberStatusPill(
                        label = if (selfTestResult.passed) "INTEGRITÄT VERIFIZIERT" else "FEHLER ERKANNT",
                        accent = if (selfTestResult.passed) CyberEmerald else CyberRed
                    )
                    DiagRow("Verfahren", selfTestResult.algorithm)
                    DiagRow("Verschlüsselung", "${selfTestResult.encryptMicros} µs")
                    DiagRow("Entschlüsselung", "${selfTestResult.decryptMicros} µs")
                    DiagRow("SHA-256 Probe", selfTestResult.sampleHash)
                }
                OutlinedButton(
                    onClick = onRunSelfTest,
                    border = BorderStroke(1.dp, CyberEmerald.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth().testTag("crypto_selftest_button")
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = CyberEmerald)
                    Spacer(Modifier.width(6.dp))
                    Text("Selbsttest ausführen", color = CyberEmerald, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun DiagRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = CyberTextMuted)
        Text(value, style = MaterialTheme.typography.labelSmall, color = CyberTextPrimary)
    }
}
