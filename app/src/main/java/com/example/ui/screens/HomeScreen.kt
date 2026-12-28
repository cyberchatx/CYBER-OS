package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.SyncAlt
import androidx.compose.material.icons.rounded.SystemUpdateAlt
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.db.OsToggleEntity
import com.example.data.db.StoreAppEntity
import com.example.data.repository.SandboxVerification
import com.example.data.system.DeviceTelemetry
import com.example.ui.components.AppIconBadge
import com.example.ui.components.CyberGlassCard
import com.example.ui.components.CyberLocalImage
import com.example.ui.components.CyberShieldGauge
import com.example.ui.components.CyberStatusPill
import com.example.ui.components.cyberIconForKey
import com.example.ui.theme.CyberBorder
import com.example.ui.theme.CyberCard
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.CyberEmerald
import com.example.ui.theme.CyberSurface
import com.example.ui.theme.CyberTextMuted
import com.example.ui.theme.CyberTextPrimary
import com.example.ui.theme.CyberTextSecondary
import com.example.ui.theme.CyberVoid
import com.example.viewmodel.CyberTab
import com.example.viewmodel.OverlayScreen
import com.example.viewmodel.UpdateCycleInfo
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    privacyScore: Int,
    blockedTrackers: Int,
    installedAppsCount: Int,
    osToggles: List<OsToggleEntity>,
    pinnedApps: List<StoreAppEntity>,
    telemetry: DeviceTelemetry,
    deviceFingerprint: String,
    updateCycle: UpdateCycleInfo,
    launchedApp: StoreAppEntity?,
    launchedSandbox: SandboxVerification?,
    onToggleControl: (OsToggleEntity) -> Unit,
    onOpenTab: (CyberTab) -> Unit,
    onOpenOverlay: (OverlayScreen) -> Unit,
    onLaunchApp: (StoreAppEntity) -> Unit,
    onReverifySandbox: () -> Unit,
    onCloseSandbox: () -> Unit,
    onRunAudit: () -> Unit
) {
    var currentTime by remember { mutableStateOf(formatTime()) }
    var currentDate by remember { mutableStateOf(formatDate()) }

    LaunchedEffect(Unit) {
        while (true) {
            currentTime = formatTime()
            currentDate = formatDate()
            delay(15_000L)
        }
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 860.dp)
                .testTag("home_screen_list"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Top Futuristic OS Bar
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "CYBER OS",
                            style = MaterialTheme.typography.headlineMedium,
                            color = CyberTextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = stringResource(R.string.os_kernel_label),
                            style = MaterialTheme.typography.labelSmall,
                            color = CyberCyan
                        )
                    }
                    CyberStatusPill(
                        label = "E2EE AKTIV",
                        accent = CyberEmerald
                    )
                }
            }

            // Hero Wallpaper Card with Live Clock + Shield Gauge
            item {
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = CyberSurface,
                    border = BorderStroke(1.dp, CyberCyan.copy(alpha = 0.28f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(modifier = Modifier.fillMaxWidth().height(216.dp)) {
                        CyberLocalImage(
                            drawableRes = R.drawable.img_os_hero_bg,
                            contentDescription = stringResource(R.string.cd_os_hero),
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(
                                            CyberVoid.copy(alpha = 0.88f),
                                            CyberVoid.copy(alpha = 0.56f),
                                            CyberVoid.copy(alpha = 0.35f)
                                        )
                                    )
                                )
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(20.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = currentTime,
                                    style = MaterialTheme.typography.displayLarge,
                                    color = CyberTextPrimary
                                )
                                Text(
                                    text = currentDate,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = CyberTextSecondary
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    MetricChip(
                                        label = "$blockedTrackers Filter aktiv",
                                        color = CyberEmerald
                                    )
                                    MetricChip(
                                        label = "$installedAppsCount Apps",
                                        color = CyberCyan
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                CyberShieldGauge(score = privacyScore, sizeDp = 112.dp)
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "ID ${deviceFingerprint.take(8)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CyberTextMuted
                                )
                            }
                        }
                    }
                }
            }

            // Smart Action Row: CORTEX + Quick Audit
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CyberGlassCard(
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_open_cortex_card"),
                        highlighted = true,
                        accentColor = CyberCyan,
                        onClick = { onOpenTab(CyberTab.CORTEX) }
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(CyberCyan.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        tint = CyberCyan,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                    contentDescription = null,
                                    tint = CyberCyan,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Text(
                                text = "CORTEX KI",
                                style = MaterialTheme.typography.titleMedium,
                                color = CyberTextPrimary
                            )
                            Text(
                                text = "Intelligenter Assistent & Audit",
                                style = MaterialTheme.typography.bodySmall,
                                color = CyberTextSecondary,
                                maxLines = 2
                            )
                        }
                    }

                    CyberGlassCard(
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_run_audit_card"),
                        highlighted = false,
                        accentColor = CyberEmerald,
                        onClick = onRunAudit
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(CyberEmerald.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.VerifiedUser,
                                        contentDescription = null,
                                        tint = CyberEmerald,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Text(
                                    text = "LIVE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CyberEmerald
                                )
                            }
                            Text(
                                text = "Sicherheits-Audit",
                                style = MaterialTheme.typography.titleMedium,
                                color = CyberTextPrimary
                            )
                            Text(
                                text = "Krypto- & Firewall-Test starten",
                                style = MaterialTheme.typography.bodySmall,
                                color = CyberTextSecondary,
                                maxLines = 2
                            )
                        }
                    }
                }
            }

            // Hardware, Telephony, Real Apps & 30-Day Updates Grid
            item {
                SectionHeader(
                    title = "Telefon, Module & Updates",
                    subtitle = "v${updateCycle.currentVersion}"
                )
                Spacer(modifier = Modifier.height(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        ModuleQuickTile(
                            icon = Icons.Rounded.Call,
                            title = "CyberFon (SIM)",
                            subtitle = "Echte Mobilfunk-Anrufe",
                            accent = CyberEmerald,
                            testTag = "home_open_phone_card",
                            onClick = { onOpenOverlay(OverlayScreen.PHONE) },
                            modifier = Modifier.weight(1f)
                        )
                        ModuleQuickTile(
                            icon = Icons.Rounded.Public,
                            title = "Vektor Browser",
                            subtitle = "Tracker-freies Web",
                            accent = CyberCyan,
                            testTag = "home_open_browser_card",
                            onClick = { onOpenOverlay(OverlayScreen.BROWSER) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        ModuleQuickTile(
                            icon = Icons.Rounded.Key,
                            title = "PassTresor",
                            subtitle = "Generator & 2FA TOTP",
                            accent = CyberCyan,
                            testTag = "home_open_passtresor_card",
                            onClick = { onOpenOverlay(OverlayScreen.PASSTRESOR) },
                            modifier = Modifier.weight(1f)
                        )
                        ModuleQuickTile(
                            icon = Icons.Rounded.SystemUpdateAlt,
                            title = "30-Tage Updates",
                            subtitle = "KI-Wächter • in ${updateCycle.daysUntilNextUpdate} T.",
                            accent = CyberEmerald,
                            testTag = "home_open_updates_card",
                            onClick = { onOpenOverlay(OverlayScreen.UPDATES) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        ModuleQuickTile(
                            icon = Icons.Rounded.Usb,
                            title = "Serial-USB",
                            subtitle = "Verschlüsselter Transfer",
                            accent = CyberEmerald,
                            testTag = "home_open_usb_card",
                            onClick = { onOpenOverlay(OverlayScreen.USB_SERIAL) },
                            modifier = Modifier.weight(1f)
                        )
                        ModuleQuickTile(
                            icon = Icons.Rounded.Bluetooth,
                            title = "Cyber Pairing",
                            subtitle = "BT/NFC Nummer teilen",
                            accent = CyberCyan,
                            testTag = "home_open_pairing_card",
                            onClick = { onOpenOverlay(OverlayScreen.PAIRING) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    ModuleQuickTile(
                        icon = Icons.Rounded.SyncAlt,
                        title = "Cyber To New Cyber",
                        subtitle = "Verschlüsselte Kabel- / Bluetooth-Migration",
                        accent = CyberEmerald,
                        testTag = "home_open_migration_card",
                        onClick = { onOpenOverlay(OverlayScreen.MIGRATION) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Control Center Header
            item {
                SectionHeader(
                    title = "Schutz-Kontrollzentrum",
                    subtitle = "${osToggles.count { it.isEnabled }}/${osToggles.size} aktiv"
                )
            }

            // 2-column futuristic quick toggles grid
            items(osToggles.chunked(2)) { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    pair.forEach { toggle ->
                        QuickControlTile(
                            toggle = toggle,
                            onClick = { onToggleControl(toggle) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (pair.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }

            // Real Device Telemetry Strip
            item {
                SectionHeader(
                    title = "System-Telemetrie",
                    subtitle = telemetry.networkTransport
                )
                Spacer(modifier = Modifier.height(10.dp))
                CyberGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            TelemetryMiniStat(
                                icon = Icons.Rounded.Memory,
                                label = "RAM",
                                value = "${telemetry.ramPercent}%",
                                detail = "${telemetry.ramUsedMb}/${telemetry.ramTotalMb} MB",
                                progress = telemetry.ramPercent / 100f,
                                accent = CyberCyan,
                                modifier = Modifier.weight(1f)
                            )
                            TelemetryMiniStat(
                                icon = Icons.Rounded.Storage,
                                label = "Speicher",
                                value = "${telemetry.storagePercent}%",
                                detail = String.format(Locale.GERMAN, "%.1f/%.0f GB", telemetry.storageUsedGb, telemetry.storageTotalGb),
                                progress = telemetry.storagePercent / 100f,
                                accent = CyberEmerald,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            TelemetryMiniStat(
                                icon = if (telemetry.isCharging) Icons.Rounded.BatteryChargingFull else Icons.Rounded.BatteryStd,
                                label = "Akku",
                                value = "${telemetry.batteryPercent}%",
                                detail = String.format(Locale.GERMAN, "%.1f °C • %s", telemetry.batteryTempC, if (telemetry.isCharging) "Lädt" else "Entlädt"),
                                progress = telemetry.batteryPercent / 100f,
                                accent = if (telemetry.batteryPercent > 25) CyberEmerald else MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.weight(1f)
                            )
                            TelemetryMiniStat(
                                icon = Icons.Rounded.NetworkCheck,
                                label = "Netzschicht",
                                value = telemetry.networkTransport.take(11),
                                detail = "API ${telemetry.hostApiLevel} • ${telemetry.cpuAbi}",
                                progress = 1f,
                                accent = CyberCyan,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // Pinned OS Dock
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Angeheftete Open-Source-Apps",
                        style = MaterialTheme.typography.titleMedium,
                        color = CyberTextPrimary
                    )
                    Surface(
                        onClick = { onOpenTab(CyberTab.STORE) },
                        shape = RoundedCornerShape(50),
                        color = Color.Transparent,
                        modifier = Modifier.testTag("home_open_store_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Storefront,
                                contentDescription = null,
                                tint = CyberCyan,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Store öffnen",
                                style = MaterialTheme.typography.labelLarge,
                                color = CyberCyan
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                if (pinnedApps.isEmpty()) {
                    CyberGlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { onOpenTab(CyberTab.STORE) }
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(Icons.Rounded.Storefront, contentDescription = null, tint = CyberCyan)
                            Text(
                                text = "Hefte Apps aus dem Cyber Vault Store an deinen OS-Dock an.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = CyberTextSecondary
                            )
                        }
                    }
                } else {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(vertical = 4.dp)
                    ) {
                        items(pinnedApps, key = { it.id }) { app ->
                            CyberGlassCard(
                                modifier = Modifier
                                    .width(126.dp)
                                    .testTag("dock_app_${app.id}"),
                                onClick = { onLaunchApp(app) }
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    AppIconBadge(
                                        iconKey = app.iconKey,
                                        accentHex = app.accentHex,
                                        sizeDp = 48.dp
                                    )
                                    Text(
                                        text = app.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = CyberTextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "0 Tracker",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = CyberEmerald
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }

    if (launchedApp != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = onCloseSandbox,
            sheetState = sheetState,
            containerColor = CyberSurface,
            contentColor = CyberTextPrimary
        ) {
            AppSandboxSheet(
                app = launchedApp,
                sandbox = launchedSandbox,
                onReverify = onReverifySandbox,
                onClose = onCloseSandbox
            )
        }
    }
}

@Composable
private fun QuickControlTile(
    toggle: OsToggleEntity,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgColor by animateColorAsState(
        targetValue = if (toggle.isEnabled) CyberCyan.copy(alpha = 0.14f) else CyberCard.copy(alpha = 0.85f),
        animationSpec = tween(220),
        label = "toggle_bg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (toggle.isEnabled) CyberCyan.copy(alpha = 0.62f) else CyberBorder,
        animationSpec = tween(220),
        label = "toggle_border"
    )
    val accent = if (toggle.isEnabled) CyberCyan else CyberTextMuted

    Surface(
        onClick = onClick,
        modifier = modifier
            .testTag("os_toggle_${toggle.id}"),
        shape = RoundedCornerShape(18.dp),
        color = bgColor,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = cyberIconForKey(toggle.iconKey),
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (toggle.isEnabled) CyberEmerald.copy(alpha = 0.2f) else Color(0xFF1A2538))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = if (toggle.isEnabled) "AN" else "AUS",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (toggle.isEnabled) CyberEmerald else CyberTextMuted,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            Text(
                text = toggle.title,
                style = MaterialTheme.typography.titleSmall,
                color = CyberTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = toggle.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = CyberTextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TelemetryMiniStat(
    icon: ImageVector,
    label: String,
    value: String,
    detail: String,
    progress: Float,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(CyberVoid.copy(alpha = 0.55f))
            .border(1.dp, CyberBorder.copy(alpha = 0.8f), RoundedCornerShape(14.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, color = CyberTextMuted)
        }
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            color = CyberTextPrimary,
            maxLines = 1
        )
        LinearProgressIndicator(
            progress = { progress.coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(RoundedCornerShape(50)),
            color = accent,
            trackColor = Color(0xFF1A283F)
        )
        Text(
            text = detail,
            style = MaterialTheme.typography.labelSmall,
            color = CyberTextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun MetricChip(label: String, color: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(color.copy(alpha = 0.14f))
            .border(1.dp, color.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

@Composable
private fun SectionHeader(title: String, subtitle: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = CyberTextPrimary
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.labelMedium,
            color = CyberCyan
        )
    }
}

@Composable
private fun AppSandboxSheet(
    app: StoreAppEntity,
    sandbox: SandboxVerification?,
    onReverify: () -> Unit,
    onClose: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AppIconBadge(iconKey = app.iconKey, accentHex = app.accentHex, sizeDp = 52.dp)
                Column {
                    Text(app.name, style = MaterialTheme.typography.headlineSmall, color = CyberTextPrimary)
                    Text(app.packageName, style = MaterialTheme.typography.labelSmall, color = CyberCyan)
                }
            }
            IconButton(onClick = onClose, modifier = Modifier.testTag("sandbox_close_button")) {
                Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cd_close), tint = CyberTextSecondary)
            }
        }

        CyberGlassCard(highlighted = true, accentColor = CyberEmerald) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(Icons.Rounded.Shield, contentDescription = null, tint = CyberEmerald)
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = if (sandbox?.exists == true) "Lokale Sandbox verifiziert" else "Sandbox-Manifest prüfen",
                        style = MaterialTheme.typography.titleSmall,
                        color = CyberEmerald
                    )
                    Text(
                        text = if (sandbox?.exists == true) {
                            "manifest.json • ${sandbox.sizeBytes} Bytes • SHA-256 ${sandbox.sha256Hex.take(14).uppercase()}…"
                        } else {
                            "Lizenz ${app.license} • Noch kein lokales Manifest gefunden"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = CyberTextSecondary
                    )
                }
            }
        }

        Text(app.description, style = MaterialTheme.typography.bodyMedium, color = CyberTextSecondary)

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            app.permissionsCsv.split(",").forEach { perm ->
                CyberStatusPill(label = perm.trim(), accent = CyberCyan)
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedButton(
                onClick = onReverify,
                modifier = Modifier.weight(1f).height(48.dp).testTag("sandbox_reverify_button"),
                border = BorderStroke(1.dp, CyberEmerald.copy(alpha = 0.6f))
            ) {
                Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = CyberEmerald, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Integrität prüfen", color = CyberEmerald)
            }
            Button(
                onClick = onClose,
                modifier = Modifier.weight(1f).height(48.dp),
                colors = ButtonDefaults.buttonColors(containerColor = CyberCyan, contentColor = CyberVoid)
            ) {
                Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Schließen", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun ModuleQuickTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accent: Color,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    CyberGlassCard(
        modifier = modifier.testTag(testTag),
        highlighted = true,
        accentColor = accent,
        cornerRadius = 18.dp,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = CyberTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = CyberTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

private fun formatTime(): String =
    SimpleDateFormat("HH:mm", Locale.GERMAN).format(Date())

private fun formatDate(): String =
    SimpleDateFormat("EEEE, d. MMMM", Locale.GERMAN).format(Date())
