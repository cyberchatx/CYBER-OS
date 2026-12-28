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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SystemUpdateAlt
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.db.StoreAppEntity
import com.example.ui.components.AppIconBadge
import com.example.ui.components.CyberGlassCard
import com.example.ui.components.CyberLocalImage
import com.example.ui.components.CyberStatusPill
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
import com.example.viewmodel.InstallProgressState
import java.util.Locale

private val STORE_CATEGORIES = listOf(
    "Alle",
    "Sicherheit",
    "Kommunikation",
    "Netzwerk",
    "Werkzeuge",
    "Medien",
    "Wissen"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppStoreScreen(
    apps: List<StoreAppEntity>,
    totalAppsCount: Int,
    installedAppsCount: Int,
    searchQuery: String,
    selectedCategory: String,
    installProgress: InstallProgressState?,
    daysUntilNextUpdate: Int,
    onOpenUpdates: () -> Unit,
    onOpenApp: (StoreAppEntity) -> Unit,
    onSearchChange: (String) -> Unit,
    onSelectCategory: (String) -> Unit,
    onInstallApp: (StoreAppEntity) -> Unit,
    onUninstallApp: (StoreAppEntity) -> Unit,
    onTogglePin: (StoreAppEntity) -> Unit
) {
    var selectedApp by remember { mutableStateOf<StoreAppEntity?>(null) }

    // Keep detail sheet synced with latest DB state
    val activeDetail = selectedApp?.let { sel -> apps.firstOrNull { it.id == sel.id } ?: sel }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 860.dp)
                .testTag("app_store_list"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header Banner
            item {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = CyberSurface,
                    border = BorderStroke(1.dp, CyberCyan.copy(alpha = 0.28f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(modifier = Modifier.fillMaxWidth().height(142.dp)) {
                        CyberLocalImage(
                            drawableRes = R.drawable.img_store_banner,
                            contentDescription = stringResource(R.string.cd_store_banner),
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(CyberVoid.copy(alpha = 0.9f), CyberVoid.copy(alpha = 0.45f))
                                    )
                                )
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(18.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            CyberStatusPill(
                                label = "CYBER VAULT • 100% OPEN SOURCE",
                                accent = CyberEmerald
                            )
                            Column {
                                Text(
                                    text = "App Store",
                                    style = MaterialTheme.typography.headlineLarge,
                                    color = CyberTextPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "$totalAppsCount reale Module • Alle sofort nutzbar • 0 Tracker",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = CyberTextSecondary
                                )
                            }
                        }
                    }
                }
            }

            // 30-Day Firebase Update Pill Card
            item {
                CyberGlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("store_open_updates_card"),
                    highlighted = true,
                    accentColor = CyberCyan,
                    cornerRadius = 16.dp,
                    onClick = onOpenUpdates
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SystemUpdateAlt,
                            contentDescription = null,
                            tint = CyberCyan,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "30-Tage-Update-Zyklus • Nächstes in $daysUntilNextUpdate Tagen",
                                style = MaterialTheme.typography.titleSmall,
                                color = CyberTextPrimary
                            )
                            Text(
                                text = "KI-Schwachstellen-Wächter & neue Open-Source-Apps über Firebase",
                                style = MaterialTheme.typography.bodySmall,
                                color = CyberTextSecondary
                            )
                        }
                        CyberStatusPill(label = "PRÜFEN", accent = CyberEmerald)
                    }
                }
            }

            // Search bar
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("store_search_input"),
                    singleLine = true,
                    placeholder = { Text("Apps, Lizenzen oder Entwickler suchen…", color = CyberTextMuted) },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = stringResource(R.string.cd_search), tint = CyberCyan) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchChange("") }) {
                                Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cd_close), tint = CyberTextMuted)
                            }
                        }
                    },
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CyberCyan,
                        unfocusedBorderColor = CyberBorder,
                        focusedContainerColor = CyberSurface,
                        unfocusedContainerColor = CyberSurface,
                        focusedTextColor = CyberTextPrimary,
                        unfocusedTextColor = CyberTextPrimary
                    )
                )
            }

            // Categories
            item {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(STORE_CATEGORIES) { cat ->
                        val active = cat == selectedCategory
                        FilterChip(
                            selected = active,
                            onClick = { onSelectCategory(cat) },
                            label = { Text(cat, style = MaterialTheme.typography.labelLarge) },
                            modifier = Modifier.testTag("store_cat_$cat"),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CyberCyan.copy(alpha = 0.2f),
                                selectedLabelColor = CyberCyan,
                                containerColor = CyberCard,
                                labelColor = CyberTextSecondary
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = active,
                                borderColor = CyberBorder,
                                selectedBorderColor = CyberCyan.copy(alpha = 0.65f)
                            )
                        )
                    }
                }
            }

            // App cards
            if (apps.isEmpty()) {
                item {
                    CyberGlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(24.dp).fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.Search, contentDescription = null, tint = CyberTextMuted, modifier = Modifier.size(32.dp))
                            Text("Keine passenden Pakete gefunden", style = MaterialTheme.typography.titleMedium, color = CyberTextPrimary)
                            Text("Probiere einen anderen Suchbegriff oder wähle „Alle“.", style = MaterialTheme.typography.bodySmall, color = CyberTextSecondary)
                        }
                    }
                }
            } else {
                items(apps, key = { it.id }) { app ->
                    val currentProgress = if (installProgress?.appId == app.id) installProgress else null
                    StoreAppCard(
                        app = app,
                        installProgress = currentProgress,
                        onOpenDetails = { selectedApp = app },
                        onOpenApp = { onOpenApp(app) },
                        onInstall = { onInstallApp(app) },
                        onTogglePin = { onTogglePin(app) }
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(18.dp)) }
        }
    }

    if (activeDetail != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val currentProgress = if (installProgress?.appId == activeDetail.id) installProgress else null
        ModalBottomSheet(
            onDismissRequest = { selectedApp = null },
            sheetState = sheetState,
            containerColor = CyberSurface,
            contentColor = CyberTextPrimary
        ) {
            AppDetailSheet(
                app = activeDetail,
                installProgress = currentProgress,
                onOpenApp = {
                    val target = activeDetail
                    selectedApp = null
                    onOpenApp(target)
                },
                onInstall = { onInstallApp(activeDetail) },
                onUninstall = {
                    onUninstallApp(activeDetail)
                    selectedApp = null
                },
                onTogglePin = { onTogglePin(activeDetail) }
            )
        }
    }
}

@Composable
private fun StoreAppCard(
    app: StoreAppEntity,
    installProgress: InstallProgressState?,
    onOpenDetails: () -> Unit,
    onOpenApp: () -> Unit,
    onInstall: () -> Unit,
    onTogglePin: () -> Unit
) {
    CyberGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("store_app_card_${app.id}"),
        highlighted = app.isInstalled,
        accentColor = if (app.isInstalled) CyberEmerald else CyberCyan,
        onClick = onOpenDetails
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AppIconBadge(iconKey = app.iconKey, accentHex = app.accentHex, sizeDp = 50.dp)
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(
                            text = app.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = CyberTextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Icon(
                            imageVector = Icons.Rounded.Verified,
                            contentDescription = "Signierter Open-Source-Build",
                            tint = CyberEmerald,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                    Text(
                        text = app.summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = CyberTextSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        TagBadge(app.license, CyberCyan)
                        TagBadge("Audit ${app.auditGrade}", CyberEmerald)
                        Text(
                            text = if (app.sizeMb <= 0f) "Integriert" else String.format(Locale.GERMAN, "%.1f MB", app.sizeMb),
                            style = MaterialTheme.typography.labelSmall,
                            color = CyberTextMuted
                        )
                    }
                }

                if (app.isInstalled) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onTogglePin,
                            modifier = Modifier.testTag("pin_app_${app.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PushPin,
                                contentDescription = stringResource(R.string.cd_pin_app),
                                tint = if (app.isPinned) CyberCyan else CyberTextMuted
                            )
                        }
                        Button(
                            onClick = onOpenApp,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = CyberEmerald, contentColor = CyberVoid),
                            modifier = Modifier.testTag("open_app_${app.id}")
                        ) {
                            Text("Öffnen", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        }
                    }
                } else {
                    Button(
                        onClick = onInstall,
                        enabled = installProgress == null,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = CyberCyan, contentColor = CyberVoid),
                        modifier = Modifier.testTag("install_app_${app.id}")
                    ) {
                        Text("Laden", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    }
                }
            }

            if (installProgress != null) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    LinearProgressIndicator(
                        progress = { installProgress.progress },
                        modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(50)),
                        color = CyberEmerald,
                        trackColor = Color(0xFF1A283F)
                    )
                    Text(
                        text = installProgress.stageLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = CyberCyan
                    )
                }
            }
        }
    }
}

@Composable
private fun AppDetailSheet(
    app: StoreAppEntity,
    installProgress: InstallProgressState?,
    onOpenApp: () -> Unit,
    onInstall: () -> Unit,
    onUninstall: () -> Unit,
    onTogglePin: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            AppIconBadge(iconKey = app.iconKey, accentHex = app.accentHex, sizeDp = 58.dp)
            Column(modifier = Modifier.weight(1f)) {
                Text(app.name, style = MaterialTheme.typography.headlineSmall, color = CyberTextPrimary)
                Text("${app.developer} • v${app.version}", style = MaterialTheme.typography.bodySmall, color = CyberCyan)
                Text(app.packageName, style = MaterialTheme.typography.labelSmall, color = CyberTextMuted)
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CyberStatusPill(label = app.license, accent = CyberCyan)
            CyberStatusPill(label = "AUDIT ${app.auditGrade}", accent = CyberEmerald)
            CyberStatusPill(label = "${app.trackersCount} TRACKER", accent = CyberEmerald)
        }

        Text(app.description, style = MaterialTheme.typography.bodyMedium, color = CyberTextSecondary)

        CyberGlassCard(cornerRadius = 14.dp) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.Shield, contentDescription = null, tint = CyberEmerald, modifier = Modifier.size(16.dp))
                    Text("Quellcode- & Berechtigungs-Audit", style = MaterialTheme.typography.titleSmall, color = CyberTextPrimary)
                }
                Text("SHA-256 Signatur: ${app.sourceHashPrefix}…", style = MaterialTheme.typography.labelSmall, color = CyberCyan)
                Text("Berechtigungen: ${app.permissionsCsv}", style = MaterialTheme.typography.bodySmall, color = CyberTextSecondary)
            }
        }

        if (installProgress != null) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                LinearProgressIndicator(
                    progress = { installProgress.progress },
                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(50)),
                    color = CyberEmerald
                )
                Text(installProgress.stageLabel, style = MaterialTheme.typography.labelSmall, color = CyberCyan)
            }
        }

        if (app.isInstalled) {
            Button(
                onClick = onOpenApp,
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("detail_open_app_${app.id}"),
                colors = ButtonDefaults.buttonColors(containerColor = CyberEmerald, contentColor = CyberVoid)
            ) {
                Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("${app.name} öffnen", fontWeight = FontWeight.Bold)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (app.sizeMb > 0f) {
                    OutlinedButton(
                        onClick = onUninstall,
                        modifier = Modifier.weight(1f),
                        border = BorderStroke(1.dp, CyberRed.copy(alpha = 0.5f))
                    ) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = CyberRed, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Entfernen", color = CyberRed)
                    }
                }
                OutlinedButton(
                    onClick = onTogglePin,
                    modifier = Modifier.weight(1f),
                    border = BorderStroke(1.dp, CyberCyan.copy(alpha = 0.55f))
                ) {
                    Icon(
                        imageVector = if (app.isPinned) Icons.Rounded.CheckCircle else Icons.Rounded.PushPin,
                        contentDescription = null,
                        tint = CyberCyan,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(if (app.isPinned) "Angeheftet" else "An Dock heften", color = CyberCyan)
                }
            }
        } else {
            Button(
                onClick = onInstall,
                enabled = installProgress == null,
                modifier = Modifier.fillMaxWidth().height(50.dp),
                colors = ButtonDefaults.buttonColors(containerColor = CyberCyan, contentColor = CyberVoid)
            ) {
                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    String.format(Locale.GERMAN, "Verifiziert installieren (%.1f MB)", app.sizeMb),
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun TagBadge(label: String, color: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(color.copy(alpha = 0.12f))
            .border(1.dp, color.copy(alpha = 0.35f), RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = color, maxLines = 1)
    }
}
