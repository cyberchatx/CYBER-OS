package com.example.ui.navigation

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.CyberGridBackground
import com.example.ui.screens.AppStoreScreen
import com.example.ui.screens.BrowserScreen
import com.example.ui.screens.ChatDetailScreen
import com.example.ui.screens.CortexScreen
import com.example.ui.screens.CyberPairingScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.MessengerScreen
import com.example.ui.screens.MigrationScreen
import com.example.ui.screens.NotesScreen
import com.example.ui.screens.PassTresorScreen
import com.example.ui.screens.PhoneScreen
import com.example.ui.screens.PrivacyCenterScreen
import com.example.ui.screens.UpdateCenterScreen
import com.example.ui.screens.UsbSerialScreen
import com.example.ui.theme.CyberCard
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.CyberEmerald
import com.example.ui.theme.CyberSurface
import com.example.ui.theme.CyberTextMuted
import com.example.ui.theme.CyberTextPrimary
import com.example.ui.theme.CyberVoid
import com.example.viewmodel.CyberOsViewModel
import com.example.viewmodel.CyberTab
import com.example.viewmodel.OverlayScreen

private data class NavItemSpec(
    val tab: CyberTab,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val NAV_ITEMS = listOf(
    NavItemSpec(CyberTab.HOME, "OS", Icons.Rounded.Dashboard, Icons.Outlined.Dashboard),
    NavItemSpec(CyberTab.CORTEX, "CORTEX", Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome),
    NavItemSpec(CyberTab.MESSENGER, "Chat", Icons.Rounded.ChatBubble, Icons.Outlined.ChatBubbleOutline),
    NavItemSpec(CyberTab.STORE, "Store", Icons.Rounded.Storefront, Icons.Outlined.Storefront),
    NavItemSpec(CyberTab.PRIVACY, "Schild", Icons.Rounded.Shield, Icons.Outlined.Shield)
)

@Composable
fun CyberOsApp(viewModel: CyberOsViewModel) {
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val overlayScreen by viewModel.overlayScreen.collectAsStateWithLifecycle()
    val activeContact by viewModel.activeContact.collectAsStateWithLifecycle()
    val activeMessages by viewModel.activeMessages.collectAsStateWithLifecycle()
    val contacts by viewModel.contacts.collectAsStateWithLifecycle()
    val lastPreviews by viewModel.lastMessagePreviews.collectAsStateWithLifecycle()
    val unreadCount by viewModel.totalUnreadMessages.collectAsStateWithLifecycle()
    val showCiphertext by viewModel.showCiphertextMode.collectAsStateWithLifecycle()

    val osToggles by viewModel.osToggles.collectAsStateWithLifecycle()
    val pinnedApps by viewModel.pinnedApps.collectAsStateWithLifecycle()
    val allApps by viewModel.storeApps.collectAsStateWithLifecycle()
    val filteredApps by viewModel.filteredStoreApps.collectAsStateWithLifecycle()
    val storeSearch by viewModel.storeSearchQuery.collectAsStateWithLifecycle()
    val storeCategory by viewModel.storeCategory.collectAsStateWithLifecycle()
    val installProgress by viewModel.installProgress.collectAsStateWithLifecycle()
    val launchedApp by viewModel.launchedApp.collectAsStateWithLifecycle()
    val launchedSandbox by viewModel.launchedSandbox.collectAsStateWithLifecycle()

    val firewallRules by viewModel.firewallRules.collectAsStateWithLifecycle()
    val vaultNotes by viewModel.vaultNotes.collectAsStateWithLifecycle()
    val privacyScore by viewModel.privacyScore.collectAsStateWithLifecycle()
    val blockedTrackers by viewModel.totalBlockedTrackers.collectAsStateWithLifecycle()
    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
    val auditReport by viewModel.auditReport.collectAsStateWithLifecycle()
    val selfTestResult by viewModel.selfTestResult.collectAsStateWithLifecycle()
    val isRunningAudit by viewModel.isRunningAudit.collectAsStateWithLifecycle()

    val cortexHistory by viewModel.cortexHistory.collectAsStateWithLifecycle()
    val cortexState by viewModel.cortexState.collectAsStateWithLifecycle()
    val includeContext by viewModel.includePrivacyContextInAi.collectAsStateWithLifecycle()
    val cortexCodingMode by viewModel.cortexCodingMode.collectAsStateWithLifecycle()
    val selectedCodingLanguage by viewModel.selectedCodingLanguage.collectAsStateWithLifecycle()

    val updateCycle by viewModel.updateCycle.collectAsStateWithLifecycle()
    val aiSecurityReport by viewModel.aiSecurityReport.collectAsStateWithLifecycle()
    val isScanningSecurity by viewModel.isScanningSecurity.collectAsStateWithLifecycle()
    val securityScanError by viewModel.securityScanError.collectAsStateWithLifecycle()
    val firebaseSyncState by viewModel.firebaseSyncState.collectAsStateWithLifecycle()

    val usbDevices by viewModel.usbDevices.collectAsStateWithLifecycle()
    val pairingStatus by viewModel.pairingStatus.collectAsStateWithLifecycle()
    val ownPairingName by viewModel.ownPairingName.collectAsStateWithLifecycle()
    val ownPairingPhone by viewModel.ownPairingPhone.collectAsStateWithLifecycle()
    val pairingToken by viewModel.pairingToken.collectAsStateWithLifecycle()
    val isBtPairingListening by viewModel.isBtPairingListening.collectAsStateWithLifecycle()
    val isNfcWriteArmed by viewModel.isNfcWriteArmed.collectAsStateWithLifecycle()
    val isBtMigrationListening by viewModel.isBtMigrationListening.collectAsStateWithLifecycle()

    val telephonyStatus by viewModel.telephonyStatus.collectAsStateWithLifecycle()
    val callLogs by viewModel.callLogs.collectAsStateWithLifecycle()
    val contactPhones by viewModel.contactPhones.collectAsStateWithLifecycle()
    val pendingDialNumber by viewModel.pendingDialNumber.collectAsStateWithLifecycle()

    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(snackbarMessage) {
        val msg = snackbarMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeSnackbar()
        }
    }

    val accentGlow = when (selectedTab) {
        CyberTab.PRIVACY -> CyberEmerald
        CyberTab.MESSENGER -> CyberEmerald
        else -> CyberCyan
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        CyberGridBackground(accentGlow = accentGlow) {
            Scaffold(
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = {
                    SnackbarHost(hostState = snackbarHostState) { data ->
                        Snackbar(
                            snackbarData = data,
                            containerColor = CyberCard,
                            contentColor = CyberTextPrimary,
                            actionColor = CyberCyan
                        )
                    }
                },
                bottomBar = {
                    if (!useRail && activeContact == null && overlayScreen == OverlayScreen.NONE) {
                        NavigationBar(
                            containerColor = CyberSurface.copy(alpha = 0.96f),
                            tonalElevation = 6.dp,
                            windowInsets = WindowInsets.navigationBars
                        ) {
                            NAV_ITEMS.forEach { item ->
                                val selected = selectedTab == item.tab
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { viewModel.selectTab(item.tab) },
                                    modifier = Modifier.testTag("nav_${item.tab.route}"),
                                    icon = {
                                        val iconVector = if (selected) item.selectedIcon else item.unselectedIcon
                                        if (item.tab == CyberTab.MESSENGER && unreadCount > 0) {
                                            BadgedBox(badge = { Badge(containerColor = CyberEmerald, contentColor = CyberVoid) { Text("$unreadCount") } }) {
                                                Icon(iconVector, contentDescription = item.label)
                                            }
                                        } else {
                                            Icon(iconVector, contentDescription = item.label)
                                        }
                                    },
                                    label = { Text(item.label, style = MaterialTheme.typography.labelSmall, maxLines = 1) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = CyberCyan,
                                        selectedTextColor = CyberCyan,
                                        unselectedIconColor = CyberTextMuted,
                                        unselectedTextColor = CyberTextMuted,
                                        indicatorColor = CyberCyan.copy(alpha = 0.16f)
                                    )
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useRail) {
                        NavigationRail(
                            containerColor = CyberSurface.copy(alpha = 0.94f),
                            modifier = Modifier
                                .fillMaxHeight()
                                .windowInsetsPadding(WindowInsets.navigationBars)
                        ) {
                            Spacer(modifier = Modifier.weight(1f))
                            NAV_ITEMS.forEach { item ->
                                val selected = selectedTab == item.tab
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { viewModel.selectTab(item.tab) },
                                    modifier = Modifier.testTag("rail_${item.tab.route}"),
                                    icon = {
                                        val iconVector = if (selected) item.selectedIcon else item.unselectedIcon
                                        if (item.tab == CyberTab.MESSENGER && unreadCount > 0) {
                                            BadgedBox(badge = { Badge(containerColor = CyberEmerald, contentColor = CyberVoid) { Text("$unreadCount") } }) {
                                                Icon(iconVector, contentDescription = item.label)
                                            }
                                        } else {
                                            Icon(iconVector, contentDescription = item.label)
                                        }
                                    },
                                    label = { Text(item.label, style = MaterialTheme.typography.labelSmall) },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = CyberCyan,
                                        selectedTextColor = CyberCyan,
                                        unselectedIconColor = CyberTextMuted,
                                        unselectedTextColor = CyberTextMuted,
                                        indicatorColor = CyberCyan.copy(alpha = 0.16f)
                                    )
                                )
                            }
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        Crossfade(
                            targetState = Triple(selectedTab, activeContact?.id, overlayScreen),
                            animationSpec = tween(220),
                            label = "cyber_screen_transition"
                        ) { (tab, contactId, overlay) ->
                            when {
                                overlay == OverlayScreen.UPDATES -> {
                                    UpdateCenterScreen(
                                        updateCycle = updateCycle,
                                        aiReport = aiSecurityReport,
                                        isScanning = isScanningSecurity,
                                        scanError = securityScanError,
                                        firebaseSyncState = firebaseSyncState,
                                        onBack = { viewModel.closeOverlay() },
                                        onUserSignedIn = { viewModel.onFirebaseUserSignedIn(it) },
                                        onUserSignedOut = { viewModel.onFirebaseUserSignedOut() },
                                        onRunAiScan = { viewModel.runAiVulnerabilityScan(it) },
                                        onApplyUpdate = { viewModel.applyPendingAiUpdate(it) }
                                    )
                                }
                                overlay == OverlayScreen.USB_SERIAL -> {
                                    UsbSerialScreen(
                                        isUsbHostSupported = viewModel.isUsbHostSupported,
                                        usbDevices = usbDevices,
                                        onBack = { viewModel.closeOverlay() },
                                        onRefreshDevices = { viewModel.refreshUsbDevices() },
                                        onRequestPermission = { viewModel.requestUsbPermission(it) },
                                        onSealFile = { bytes, name, mime, pin -> viewModel.sealFileForTransfer(bytes, name, mime, pin) },
                                        onUnsealFile = { json, pin -> viewModel.unsealFileFromTransfer(json, pin) },
                                        onSendOverUsb = { device, json -> viewModel.sendEncryptedEnvelopeOverUsb(device, json) },
                                        onReceiveOverUsb = { device -> viewModel.receiveEncryptedEnvelopeOverUsb(device) },
                                        onNotify = { viewModel.notify(it) }
                                    )
                                }
                                overlay == OverlayScreen.PAIRING -> {
                                    CyberPairingScreen(
                                        status = pairingStatus,
                                        ownName = ownPairingName,
                                        ownPhone = ownPairingPhone,
                                        pairingToken = pairingToken,
                                        deviceFingerprint = viewModel.deviceFingerprint,
                                        isBtListening = isBtPairingListening,
                                        isNfcWriteArmed = isNfcWriteArmed,
                                        onBack = { viewModel.closeOverlay() },
                                        onRefresh = { viewModel.refreshPairingStatus() },
                                        onSaveIdentity = { name, phone -> viewModel.savePairingIdentity(name, phone) },
                                        onImportToken = { viewModel.importPairingToken(it) },
                                        onToggleBtListening = { viewModel.toggleBluetoothPairingServer() },
                                        onSendOverBt = { device -> viewModel.sendPairingOverBluetooth(device) },
                                        onArmNfcWrite = { viewModel.armNfcTagWrite() },
                                        onCancelNfcWrite = { viewModel.cancelNfcTagWrite() },
                                        onNotify = { viewModel.notify(it) }
                                    )
                                }
                                overlay == OverlayScreen.MIGRATION -> {
                                    MigrationScreen(
                                        pairedDevices = pairingStatus.pairedDevices,
                                        isBtListening = isBtMigrationListening,
                                        onBack = { viewModel.closeOverlay() },
                                        onBuildBundle = { pin -> viewModel.buildEncryptedMigrationBundle(pin) },
                                        onRestoreBundle = { json, pin -> viewModel.restoreEncryptedMigrationBundle(json, pin) },
                                        onSendOverBt = { device, json -> viewModel.sendMigrationOverBluetooth(device, json) },
                                        onToggleBtReceive = { pin, onDone -> viewModel.startBluetoothMigrationReceive(pin, onDone) },
                                        onNotify = { viewModel.notify(it) }
                                    )
                                }
                                overlay == OverlayScreen.PHONE -> {
                                    PhoneScreen(
                                        status = telephonyStatus,
                                        callLogs = callLogs,
                                        contacts = contacts,
                                        contactPhones = contactPhones,
                                        initialNumber = pendingDialNumber,
                                        onBack = { viewModel.closeOverlay() },
                                        onRefreshStatus = { viewModel.refreshTelephonyStatus() },
                                        onPlaceCall = { num, name, sim -> viewModel.placeSimCall(num, name, sim) },
                                        onOpenDialer = { num, name -> viewModel.openSystemDialer(num, name) },
                                        onSaveContactPhone = { id, phone -> viewModel.saveContactPhone(id, phone) },
                                        onDeleteCallLog = { viewModel.deleteCallLog(it) },
                                        onClearCallLogs = { viewModel.clearCallLogs() },
                                        onNotify = { viewModel.notify(it) }
                                    )
                                }
                                overlay == OverlayScreen.BROWSER -> {
                                    BrowserScreen(
                                        onBack = { viewModel.closeOverlay() },
                                        onNotify = { viewModel.notify(it) }
                                    )
                                }
                                overlay == OverlayScreen.PASSTRESOR -> {
                                    PassTresorScreen(
                                        vaultNotes = vaultNotes,
                                        onBack = { viewModel.closeOverlay() },
                                        onSaveEntry = { title, secret, cat -> viewModel.addVaultNote(title, secret, cat) },
                                        onDeleteEntry = { viewModel.deleteVaultNote(it) },
                                        onNotify = { viewModel.notify(it) }
                                    )
                                }
                                overlay == OverlayScreen.NOTES -> {
                                    NotesScreen(
                                        notes = vaultNotes,
                                        onBack = { viewModel.closeOverlay() },
                                        onAddNote = { title, body, cat -> viewModel.addVaultNote(title, body, cat) },
                                        onDeleteNote = { viewModel.deleteVaultNote(it) }
                                    )
                                }
                                tab == CyberTab.MESSENGER && contactId != null && activeContact != null -> {
                                    ChatDetailScreen(
                                        contact = activeContact!!,
                                        messages = activeMessages,
                                        showCiphertext = showCiphertext,
                                        deviceFingerprint = viewModel.deviceFingerprint,
                                        peerCloudUid = viewModel.getPeerCloudUid(activeContact!!.id),
                                        peerPhoneNumber = contactPhones[activeContact!!.id].orEmpty(),
                                        onCallPeer = { phone -> viewModel.openPhoneWithNumber(phone) },
                                        onBack = { viewModel.closeContact() },
                                        onToggleCiphertext = { viewModel.toggleCiphertextMode() },
                                        onSendMessage = { text, burn -> viewModel.sendEncryptedMessage(text, burn) },
                                        onExportEnvelope = { msg -> viewModel.exportMessageEnvelope(msg) },
                                        onImportEnvelope = { raw -> viewModel.importEncryptedEnvelope(raw) },
                                        onToggleVerified = { viewModel.toggleContactVerified(activeContact!!) },
                                        onDeleteMessage = { viewModel.deleteEncryptedMessage(it) },
                                        onClearConversation = { viewModel.clearActiveConversation() },
                                        onDeleteContact = { viewModel.deleteActiveContact() }
                                    )
                                }
                                tab == CyberTab.HOME -> {
                                    HomeScreen(
                                        privacyScore = privacyScore,
                                        blockedTrackers = blockedTrackers,
                                        installedAppsCount = allApps.count { it.isInstalled },
                                        osToggles = osToggles,
                                        pinnedApps = pinnedApps,
                                        telemetry = telemetry,
                                        deviceFingerprint = viewModel.deviceFingerprint,
                                        updateCycle = updateCycle,
                                        launchedApp = launchedApp,
                                        launchedSandbox = launchedSandbox,
                                        onToggleControl = { viewModel.toggleOsControl(it) },
                                        onOpenTab = { viewModel.selectTab(it) },
                                        onOpenOverlay = { viewModel.openOverlay(it) },
                                        onLaunchApp = { viewModel.launchRealApp(it) },
                                        onReverifySandbox = { viewModel.reverifyLaunchedSandbox() },
                                        onCloseSandbox = { viewModel.closeAppSandbox() },
                                        onRunAudit = {
                                            viewModel.runPrivacyAudit()
                                            viewModel.selectTab(CyberTab.PRIVACY)
                                        }
                                    )
                                }
                                tab == CyberTab.CORTEX -> {
                                    CortexScreen(
                                        history = cortexHistory,
                                        uiState = cortexState,
                                        includeContext = includeContext,
                                        privacyScore = privacyScore,
                                        codingMode = cortexCodingMode,
                                        selectedLanguage = selectedCodingLanguage,
                                        onSetCodingMode = { viewModel.setCortexCodingMode(it) },
                                        onSelectLanguage = { viewModel.selectCodingLanguage(it) },
                                        onToggleContext = { viewModel.toggleIncludePrivacyContext() },
                                        onSendPrompt = { viewModel.sendCortexPrompt(it) },
                                        onSaveToVault = { title, body -> viewModel.addVaultNote(title, body, "DEV-CORE") },
                                        onNotify = { viewModel.notify(it) },
                                        onClearError = { viewModel.clearCortexError() },
                                        onClearHistory = { viewModel.clearCortexHistory() }
                                    )
                                }
                                tab == CyberTab.MESSENGER -> {
                                    MessengerScreen(
                                        contacts = contacts,
                                        lastPreviews = lastPreviews,
                                        deviceFingerprint = viewModel.deviceFingerprint,
                                        onSelectContact = { viewModel.openContact(it) },
                                        onCreateContact = { name, role, pubKey -> viewModel.createEncryptedContact(name, role, pubKey) },
                                        onImportEnvelope = { raw -> viewModel.importEncryptedEnvelope(raw) },
                                        onOpenPairing = { viewModel.openOverlay(OverlayScreen.PAIRING) }
                                    )
                                }
                                tab == CyberTab.STORE -> {
                                    AppStoreScreen(
                                        apps = filteredApps,
                                        totalAppsCount = allApps.size,
                                        installedAppsCount = allApps.count { it.isInstalled },
                                        searchQuery = storeSearch,
                                        selectedCategory = storeCategory,
                                        installProgress = installProgress,
                                        daysUntilNextUpdate = updateCycle.daysUntilNextUpdate,
                                        onOpenUpdates = { viewModel.openOverlay(OverlayScreen.UPDATES) },
                                        onOpenApp = { viewModel.launchRealApp(it) },
                                        onSearchChange = { viewModel.updateStoreSearch(it) },
                                        onSelectCategory = { viewModel.selectStoreCategory(it) },
                                        onInstallApp = { viewModel.installStoreApp(it) },
                                        onUninstallApp = { viewModel.uninstallStoreApp(it) },
                                        onTogglePin = { viewModel.togglePinApp(it) }
                                    )
                                }
                                tab == CyberTab.PRIVACY -> {
                                    PrivacyCenterScreen(
                                        privacyScore = privacyScore,
                                        blockedTrackers = blockedTrackers,
                                        firewallRules = firewallRules,
                                        vaultNotes = vaultNotes,
                                        telemetry = telemetry,
                                        auditReport = auditReport,
                                        selfTestResult = selfTestResult,
                                        isRunningAudit = isRunningAudit,
                                        deviceFingerprint = viewModel.deviceFingerprint,
                                        onUpdateRule = { viewModel.updateFirewallRule(it) },
                                        onRunAudit = { viewModel.runPrivacyAudit() },
                                        onRunSelfTest = { viewModel.runCryptoSelfTest() },
                                        onAddVaultNote = { title, body, cat -> viewModel.addVaultNote(title, body, cat) },
                                        onDeleteVaultNote = { viewModel.deleteVaultNote(it) }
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
