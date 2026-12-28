package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SystemUpdateAlt
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.data.ai.AiSecurityUpdateReport
import com.example.data.firebase.UpdateReleaseModel
import com.example.data.firebase.attemptAutoSignIn
import com.example.data.firebase.onGoogleSignInClicked
import com.example.data.firebase.signOutGoogle
import com.example.ui.components.CyberGlassCard
import com.example.ui.components.CyberStatusPill
import com.example.ui.theme.CyberAmber
import com.example.ui.theme.CyberBorder
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.CyberEmerald
import com.example.ui.theme.CyberRed
import com.example.ui.theme.CyberSurface
import com.example.ui.theme.CyberTextMuted
import com.example.ui.theme.CyberTextPrimary
import com.example.ui.theme.CyberTextSecondary
import com.example.ui.theme.CyberVoid
import com.example.viewmodel.FirebaseSyncState
import com.example.viewmodel.UpdateCycleInfo
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

@Composable
fun UpdateCenterScreen(
    updateCycle: UpdateCycleInfo,
    aiReport: AiSecurityUpdateReport?,
    isScanning: Boolean,
    scanError: String?,
    firebaseSyncState: FirebaseSyncState,
    onBack: () -> Unit,
    onUserSignedIn: (String) -> Unit,
    onUserSignedOut: () -> Unit,
    onRunAiScan: (saveToFirebase: Boolean) -> Unit,
    onApplyUpdate: (UpdateReleaseModel?) -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var isAuthLoading by remember { mutableStateOf(false) }
    var authError by remember { mutableStateOf<String?>(null) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
            val uid = auth.currentUser?.uid
            if (!uid.isNullOrBlank()) {
                onUserSignedIn(uid)
            } else {
                onUserSignedOut()
            }
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    LaunchedEffect(Unit) {
        if (currentUser == null) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                scope = scope,
                onAuthSuccess = { currentUser = Firebase.auth.currentUser },
                onUnauthenticated = { }
            )
        }
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(modifier = Modifier.fillMaxSize().widthIn(max = 860.dp)) {
            Surface(color = CyberSurface, border = BorderStroke(1.dp, CyberBorder)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("updates_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.cd_back), tint = CyberTextPrimary)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("30-Tage Updates & KI-Wächter", style = MaterialTheme.typography.titleLarge, color = CyberTextPrimary)
                        Text("Cyber OS ${updateCycle.currentVersion} • Präventive Schutz-Patches", style = MaterialTheme.typography.labelSmall, color = CyberCyan)
                    }
                    CyberStatusPill(label = "ZYKLUS #${updateCycle.cycleIndex}", accent = CyberEmerald)
                    Spacer(Modifier.width(8.dp))
                }
            }

            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // 30-Day Countdown Card
                item {
                    val progress = ((30 - updateCycle.daysUntilNextUpdate).coerceIn(0, 30) / 30f)
                    CyberGlassCard(highlighted = true, accentColor = CyberCyan) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(CyberCyan.copy(alpha = 0.12f), Color.Transparent)
                                    )
                                )
                                .padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Rounded.SystemUpdateAlt, contentDescription = null, tint = CyberCyan)
                                    Text("Nächstes Firebase-Update", style = MaterialTheme.typography.titleMedium, color = CyberTextPrimary)
                                }
                                Text(
                                    text = "${updateCycle.daysUntilNextUpdate} Tage",
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = CyberEmerald,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            LinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(50)),
                                color = CyberCyan,
                                trackColor = Color(0xFF1A283F)
                            )
                            Text(
                                text = "Alle 30 Tage werden neue Open-Source-Apps, Sicherheits-Patches und Systemfunktionen über Firebase synchronisiert.",
                                style = MaterialTheme.typography.bodySmall,
                                color = CyberTextSecondary
                            )
                            Button(
                                onClick = { onRunAiScan(currentUser != null) },
                                enabled = !isScanning,
                                colors = ButtonDefaults.buttonColors(containerColor = CyberCyan, contentColor = CyberVoid),
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("run_ai_vuln_scan_button")
                            ) {
                                if (isScanning) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = CyberVoid)
                                    Spacer(Modifier.width(8.dp))
                                    Text("KI prüft Schwachstellen…", fontWeight = FontWeight.Bold)
                                } else {
                                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("KI-Schwachstellen-Scan & Update prüfen", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                if (!scanError.isNullOrBlank()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = CyberRed.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, CyberRed.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = CyberRed)
                                Text(scanError, style = MaterialTheme.typography.bodySmall, color = CyberTextPrimary)
                            }
                        }
                    }
                }

                // AI Report Card
                if (aiReport != null) {
                    val riskColor = when (aiReport.riskLevel.uppercase()) {
                        "KRITISCH" -> CyberRed
                        "HOCH" -> CyberAmber
                        "MITTEL" -> CyberCyan
                        else -> CyberEmerald
                    }
                    item {
                        CyberGlassCard(highlighted = true, accentColor = riskColor) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    CyberStatusPill(label = "RISIKO: ${aiReport.riskLevel}", accent = riskColor)
                                    Text(aiReport.modelUsed, style = MaterialTheme.typography.labelSmall, color = CyberTextMuted)
                                }
                                Text(aiReport.headline, style = MaterialTheme.typography.titleLarge, color = CyberTextPrimary)
                                Text(aiReport.reportSummary, style = MaterialTheme.typography.bodySmall, color = CyberTextSecondary)

                                Text("Präventive Sicherheitspatches:", style = MaterialTheme.typography.titleSmall, color = CyberEmerald)
                                aiReport.patches.forEach { patch ->
                                    Row(
                                        verticalAlignment = Alignment.Top,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = CyberEmerald, modifier = Modifier.size(16.dp))
                                        Text(patch, style = MaterialTheme.typography.bodySmall, color = CyberTextPrimary)
                                    }
                                }

                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = CyberVoid.copy(alpha = 0.65f),
                                    border = BorderStroke(1.dp, CyberCyan.copy(alpha = 0.35f))
                                ) {
                                    Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text("Neue Open-Source-App im Paket:", style = MaterialTheme.typography.labelSmall, color = CyberCyan)
                                        Text("${aiReport.newAppName} (${aiReport.newAppCategory})", style = MaterialTheme.typography.titleSmall, color = CyberTextPrimary)
                                        Text(aiReport.newAppSummary, style = MaterialTheme.typography.bodySmall, color = CyberTextSecondary)
                                    }
                                }

                                Button(
                                    onClick = { onApplyUpdate(null) },
                                    colors = ButtonDefaults.buttonColors(containerColor = CyberEmerald, contentColor = CyberVoid),
                                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("apply_ai_update_button")
                                ) {
                                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Patches & neue App installieren", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                // Firebase 30-Day Sync Auth Gate Section
                item {
                    CyberGlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(
                                        imageVector = if (currentUser != null) Icons.Rounded.CloudDone else Icons.Rounded.CloudSync,
                                        contentDescription = null,
                                        tint = if (currentUser != null) CyberEmerald else CyberCyan
                                    )
                                    Text("Firebase Update-Cloud", style = MaterialTheme.typography.titleMedium, color = CyberTextPrimary)
                                }
                                if (currentUser != null) {
                                    IconButton(
                                        onClick = { signOutGoogle(credentialManager, scope) },
                                        modifier = Modifier.testTag("firebase_signout_button")
                                    ) {
                                        Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = "Abmelden", tint = CyberTextSecondary)
                                    }
                                }
                            }

                            if (currentUser == null) {
                                Text(
                                    "Melde dich optional mit Google an, um deine 30-Tage-Updates und KI-Sicherheitsscans sicher in Firebase Firestore zu speichern.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = CyberTextSecondary
                                )
                                if (!authError.isNullOrBlank()) {
                                    Text(authError!!, style = MaterialTheme.typography.bodySmall, color = CyberRed)
                                }
                                OutlinedButton(
                                    onClick = {
                                        isAuthLoading = true
                                        authError = null
                                        onGoogleSignInClicked(
                                            context = context,
                                            credentialManager = credentialManager,
                                            scope = scope,
                                            onAuthSuccess = {
                                                isAuthLoading = false
                                                currentUser = Firebase.auth.currentUser
                                            },
                                            onAuthError = { msg ->
                                                isAuthLoading = false
                                                authError = msg
                                            },
                                            onAuthCancelled = { isAuthLoading = false }
                                        )
                                    },
                                    enabled = !isAuthLoading,
                                    border = BorderStroke(1.dp, CyberCyan.copy(alpha = 0.6f)),
                                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("firebase_google_signin_button")
                                ) {
                                    if (isAuthLoading) {
                                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = CyberCyan)
                                    } else {
                                        Icon(Icons.Rounded.Security, contentDescription = null, tint = CyberCyan, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text("Mit Google für Firebase-Sync anmelden", color = CyberCyan, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            } else {
                                Text(
                                    "Verbunden als ${currentUser?.email ?: currentUser?.displayName ?: "Nutzer"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CyberEmerald
                                )
                            }
                        }
                    }
                }

                // Cloud Release History
                when (firebaseSyncState) {
                    is FirebaseSyncState.Syncing -> {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = CyberCyan)
                                Spacer(Modifier.width(8.dp))
                                Text("Synchronisiere Firebase-Updates…", style = MaterialTheme.typography.bodySmall, color = CyberTextSecondary)
                            }
                        }
                    }
                    is FirebaseSyncState.Error -> {
                        item {
                            Text(firebaseSyncState.message, style = MaterialTheme.typography.bodySmall, color = CyberRed)
                        }
                    }
                    is FirebaseSyncState.Ready -> {
                        if (firebaseSyncState.releases.isNotEmpty()) {
                            item {
                                Text("Gespeicherte 30-Tage-Releases (Firebase)", style = MaterialTheme.typography.titleMedium, color = CyberTextPrimary)
                            }
                            items(firebaseSyncState.releases, key = { it.id }) { rel ->
                                CyberGlassCard(modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text("v${rel.version} • ${rel.title}", style = MaterialTheme.typography.titleSmall, color = CyberTextPrimary, modifier = Modifier.weight(1f))
                                            CyberStatusPill(
                                                label = if (rel.applied) "INSTALLIERT" else "BEREIT",
                                                accent = if (rel.applied) CyberEmerald else CyberCyan
                                            )
                                        }
                                        Text(rel.summary, style = MaterialTheme.typography.bodySmall, color = CyberTextSecondary)
                                        Text(
                                            "${rel.patchesCount} Patches • ${rel.newAppsCount} neue App(s) • Zyklus #${rel.cycleIndex}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = CyberTextMuted
                                        )
                                        if (!rel.applied) {
                                            TextButton(onClick = { onApplyUpdate(rel) }) {
                                                Text("Jetzt anwenden", color = CyberEmerald, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        if (firebaseSyncState.scans.isNotEmpty()) {
                            item {
                                Text("KI-Sicherheitsscans (Firebase)", style = MaterialTheme.typography.titleMedium, color = CyberTextPrimary)
                            }
                            items(firebaseSyncState.scans, key = { it.id }) { scan ->
                                CyberGlassCard(modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(scan.headline, style = MaterialTheme.typography.titleSmall, color = CyberTextPrimary, modifier = Modifier.weight(1f))
                                            CyberStatusPill(label = scan.riskLevel, accent = if (scan.riskLevel == "NIEDRIG") CyberEmerald else CyberAmber)
                                        }
                                        Text(scan.reportText, style = MaterialTheme.typography.bodySmall, color = CyberTextSecondary, maxLines = 4)
                                    }
                                }
                            }
                        }
                    }
                    FirebaseSyncState.SignedOut -> Unit
                }

                item { Spacer(Modifier.height(20.dp)) }
            }
        }
    }
}
